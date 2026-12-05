/*
 * Copyright 2017 - 2026 the TODAY authors.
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

package infra.http.reactive.server;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;

import infra.core.io.FileSystemResource;
import infra.http.HttpHeaders;
import infra.http.HttpStatus;
import infra.http.MediaType;
import infra.http.codec.BodyInserters;
import infra.http.codec.ServerCodecConfigurer;
import infra.web.http.server.reactive.AbstractHttpHandlerIntegrationTests;
import infra.web.http.server.reactive.HttpServer;

import static org.assertj.core.api.Assertions.assertThat;

class ResourceHttpMessageWriterIntegrationTests extends AbstractHttpHandlerIntegrationTests {

  private static final String FILE_CONTENT = "abcdefghij";

  private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(5);

  private Path file;

  @BeforeEach
  void createFile(@TempDir Path directory) throws IOException {
    this.file = Files.writeString(directory.resolve("resource.txt"), FILE_CONTENT);
  }

  @Override
  protected HttpHandler createHttpHandler() {
    var inserter = BodyInserters.fromResource(new FileSystemResource(this.file));
    var writers = ServerCodecConfigurer.create().getWriters();
    return (request, response) -> inserter.insert(response, new ServerBodyInserterContext(request, writers, Map.of()));
  }

  @ParameterizedHttpServerTest
  void writesEntireFile(HttpServer httpServer) throws Exception {
    startServer(httpServer);

    HttpResponse<String> response = get(resourceRequest());

    assertThat(response.statusCode()).isEqualTo(HttpStatus.OK.value());
    assertThat(response.headers().firstValue(HttpHeaders.ACCEPT_RANGES)).contains("bytes");
    assertThat(response.headers().firstValue(HttpHeaders.CONTENT_TYPE)).contains(MediaType.TEXT_PLAIN_VALUE);
    assertThat(response.headers().firstValueAsLong(HttpHeaders.CONTENT_LENGTH)).hasValue(10);
    assertThat(response.headers().firstValue(HttpHeaders.CONTENT_RANGE)).isEmpty();
    assertThat(response.body()).isEqualTo(FILE_CONTENT);
  }

  @ParameterizedHttpServerTest
  void writesRequestedFileRange(HttpServer httpServer) throws Exception {
    startServer(httpServer);

    HttpResponse<String> response = get(resourceRequest().header(HttpHeaders.RANGE, "bytes=2-4"));

    assertThat(response.statusCode()).isEqualTo(HttpStatus.PARTIAL_CONTENT.value());
    assertThat(response.headers().firstValue(HttpHeaders.ACCEPT_RANGES)).contains("bytes");
    assertThat(response.headers().firstValue(HttpHeaders.CONTENT_TYPE)).contains(MediaType.TEXT_PLAIN_VALUE);
    assertThat(response.headers().firstValue(HttpHeaders.CONTENT_RANGE)).contains("bytes 2-4/10");
    assertThat(response.headers().firstValueAsLong(HttpHeaders.CONTENT_LENGTH)).hasValue(3);
    assertThat(response.body()).isEqualTo("cde");
  }

  @ParameterizedHttpServerTest
  void rejectsUnsatisfiableFileRange(HttpServer httpServer) throws Exception {
    startServer(httpServer);

    HttpResponse<String> response = get(resourceRequest().header(HttpHeaders.RANGE, "bytes=10-12"));

    assertThat(response.statusCode()).isEqualTo(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE.value());
    assertThat(response.headers().firstValue(HttpHeaders.ACCEPT_RANGES)).contains("bytes");
    assertThat(response.body()).isEmpty();
  }

  private HttpRequest.Builder resourceRequest() {
    return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + this.port + "/resource.txt"))
            .timeout(REQUEST_TIMEOUT);
  }

  private static HttpResponse<String> get(HttpRequest.Builder request) throws IOException, InterruptedException {
    return HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build()
            .send(request.GET().build(), HttpResponse.BodyHandlers.ofString());
  }

}
