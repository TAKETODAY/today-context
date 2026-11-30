/*
 * Copyright 2002-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

// Modifications Copyright 2017 - 2026 the TODAY authors.

package infra.http.codec.multipart;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.concurrent.Callable;

import infra.core.io.buffer.DataBuffer;
import infra.core.io.buffer.DataBufferUtils;
import infra.core.io.buffer.DefaultDataBufferFactory;
import infra.http.ContentDisposition;
import infra.http.HttpHeaders;
import infra.util.Assert;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;

/**
 * Default implementations of {@link Part} and subtypes.
 *
 * @author Arjen Poutsma
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
abstract class DefaultParts {

  /**
   * Create a new {@link FormFieldPart} with the given parameters.
   *
   * @param headers the part headers
   * @param value the form field value
   * @return the created part
   */
  public static FormFieldPart formFieldPart(HttpHeaders headers, String value) {
    Assert.notNull(headers, "Headers is required");
    Assert.notNull(value, "Value is required");

    return new DefaultFormFieldPart(headers, value);
  }

  /**
   * Create a new {@link Part} or {@link FilePart} with the given parameters.
   * Returns {@link FilePart} if the {@code Content-Disposition} of the given
   * headers contains a filename, or a "normal" {@link Part} otherwise
   *
   * @param headers the part headers
   * @param dataBuffers the content of the part
   * @return {@link Part} or {@link FilePart}, depending on {@link HttpHeaders#getContentDisposition()}
   */
  public static Part part(HttpHeaders headers, Flux<DataBuffer> dataBuffers) {
    Assert.notNull(headers, "Headers is required");
    Assert.notNull(dataBuffers, "DataBuffers is required");

    return partInternal(headers, new FluxContent(dataBuffers));
  }

  /**
   * Create a new {@link Part} or {@link FilePart} based on the given file.
   * Returns {@link FilePart} if the {@code Content-Disposition} of the given
   * headers contains a filename, or a "normal" {@link Part} otherwise
   *
   * @param headers the part headers
   * @param file the file
   * @param scheduler the scheduler used for reading the file
   * @return {@link Part} or {@link FilePart}, depending on {@link HttpHeaders#getContentDisposition()}
   */
  public static Part part(HttpHeaders headers, Path file, Scheduler scheduler) {
    Assert.notNull(headers, "Headers is required");
    Assert.notNull(file, "File is required");
    Assert.notNull(scheduler, "Scheduler is required");

    return partInternal(headers, new FileContent(file, scheduler));
  }

  private static Part partInternal(HttpHeaders headers, Content content) {
    String filename = headers.getContentDisposition().getFilename();
    if (filename != null) {
      return new DefaultFilePart(headers, content);
    }
    else {
      return new DefaultPart(headers, content);
    }
  }

  /**
   * Abstract base class.
   */
  private abstract static class AbstractPart implements Part {

    private final HttpHeaders headers;

    protected AbstractPart(HttpHeaders headers) {
      Assert.notNull(headers, "HttpHeaders is required");
      this.headers = headers;
    }

    @Override
    public String name() {
      String name = headers().getContentDisposition().getName();
      Assert.state(name != null, "No name available");
      return name;
    }

    @Override
    public HttpHeaders headers() {
      return this.headers;
    }
  }

  /**
   * Default implementation of {@link FormFieldPart}.
   */
  private static class DefaultFormFieldPart extends AbstractPart implements FormFieldPart {

    private final String value;

    public DefaultFormFieldPart(HttpHeaders headers, String value) {
      super(headers);
      this.value = value;
    }

    @Override
    public Flux<DataBuffer> content() {
      return Flux.defer(() -> {
        byte[] bytes = this.value.getBytes(MultipartUtils.charset(headers()));
        return Flux.just(DefaultDataBufferFactory.sharedInstance.wrap(bytes));
      });
    }

    @Override
    public String value() {
      return this.value;
    }

    @Override
    public String toString() {
      String name = headers().getContentDisposition().getName();
      if (name != null) {
        return "DefaultFormFieldPart{" + name() + "}";
      }
      else {
        return "DefaultFormFieldPart";
      }
    }
  }

  /**
   * Default implementation of {@link Part}.
   */
  private static class DefaultPart extends AbstractPart {

    protected final Content content;

    public DefaultPart(HttpHeaders headers, Content content) {
      super(headers);
      this.content = content;
    }

    @Override
    public Flux<DataBuffer> content() {
      return this.content.content();
    }

    @Override
    public Mono<Void> delete() {
      return this.content.delete();
    }

    @Override
    public String toString() {
      String name = headers().getContentDisposition().getName();
      if (name != null) {
        return "DefaultPart{" + name + "}";
      }
      else {
        return "DefaultPart";
      }
    }
  }

  /**
   * Default implementation of {@link FilePart}.
   */
  private static class DefaultFilePart extends DefaultPart implements FilePart {

    public DefaultFilePart(HttpHeaders headers, Content content) {
      super(headers, content);
    }

    @Override
    public String filename() {
      String filename = headers().getContentDisposition().getFilename();
      Assert.state(filename != null, "No filename found");
      return filename;
    }

    @Override
    public Mono<Void> transferTo(Path dest) {
      return this.content.transferTo(dest);
    }

    @Override
    public String toString() {
      ContentDisposition contentDisposition = headers().getContentDisposition();
      String name = contentDisposition.getName();
      String filename = contentDisposition.getFilename();
      if (name != null) {
        return "DefaultFilePart{" + name + " (" + filename + ")}";
      }
      else {
        return "DefaultFilePart{(" + filename + ")}";
      }
    }
  }

  /**
   * Part content abstraction.
   */
  private interface Content {

    Flux<DataBuffer> content();

    Mono<Void> transferTo(Path dest);

    Mono<Void> delete();
  }

  /**
   * {@code Content} implementation based on a flux of data buffers.
   */
  private record FluxContent(Flux<DataBuffer> content) implements Content {

    @Override
    public Mono<Void> transferTo(Path dest) {
      return DataBufferUtils.write(this.content, dest);
    }

    @Override
    public Mono<Void> delete() {
      return Mono.empty();
    }
  }

  /**
   * {@code Content} implementation based on a file.
   */
  private record FileContent(Path file, Scheduler scheduler) implements Content {

    @Override
    public Flux<DataBuffer> content() {
      return DataBufferUtils.readByteChannel(
                      () -> Files.newByteChannel(this.file, StandardOpenOption.READ),
                      DefaultDataBufferFactory.sharedInstance, 1024)
              .subscribeOn(this.scheduler);
    }

    @Override
    public Mono<Void> transferTo(Path dest) {
      return blockingOperation(() -> Files.copy(this.file, dest, StandardCopyOption.REPLACE_EXISTING));
    }

    @Override
    public Mono<Void> delete() {
      return blockingOperation(() -> {
        Files.delete(this.file);
        return null;
      });
    }

    private Mono<Void> blockingOperation(Callable<?> callable) {
      return Mono.<Void>create(sink -> {
                try {
                  callable.call();
                  sink.success();
                }
                catch (Exception ex) {
                  sink.error(ex);
                }
              })
              .subscribeOn(this.scheduler);
    }
  }

}
