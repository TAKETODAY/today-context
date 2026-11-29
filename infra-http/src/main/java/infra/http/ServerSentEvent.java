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

package infra.http;

import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.util.Objects;

import infra.core.style.ToStringBuilder;
import infra.util.ObjectUtils;

/**
 * Representation for a Server-Sent Event for use with Web support.
 *
 * @param <T> the type of data that this event contains
 * @author Sebastien Deleuze
 * @author Arjen Poutsma
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @see infra.http.codec.ServerSentEventHttpMessageWriter
 * @see <a href="https://html.spec.whatwg.org/multipage/server-sent-events.html">Server-Sent Events</a>
 * @since 1.0
 */
public final class ServerSentEvent<T extends @Nullable Object> {

  private final @Nullable String id;

  private final @Nullable String event;

  private final @Nullable Duration retry;

  private final @Nullable String comment;

  private final T data;

  private ServerSentEvent(@Nullable String id, @Nullable String event,
          @Nullable Duration retry, @Nullable String comment, T data) {

    this.id = id;
    this.event = event;
    this.retry = retry;
    this.comment = comment;
    this.data = data;
  }

  /**
   * Return the {@code id} field of this event, if available.
   */
  public @Nullable String id() {
    return this.id;
  }

  /**
   * Return the {@code event} field of this event, if available.
   */
  public @Nullable String event() {
    return this.event;
  }

  /**
   * Return the {@code retry} field of this event, if available.
   */
  public @Nullable Duration retry() {
    return this.retry;
  }

  /**
   * Return the comment of this event, if available.
   */
  public @Nullable String comment() {
    return this.comment;
  }

  /**
   * Return the {@code data} field of this event, if available.
   */
  public T data() {
    return this.data;
  }

  /**
   * Return a StringBuilder with the id, event, retry, and comment fields fully
   * serialized, and also appending "data: " if there is data.
   *
   */
  public String format() {
    StringBuilder sb = new StringBuilder();
    if (this.id != null) {
      appendAttribute("id", this.id, sb);
    }
    if (this.event != null) {
      appendAttribute("event", this.event, sb);
    }
    if (this.retry != null) {
      appendAttribute("retry", this.retry.toMillis(), sb);
    }
    if (this.comment != null) {
      sb.append(':');
      SseUtils.appendFieldValue("", this.comment, sb);
      sb.append('\n');
    }
    if (this.data != null) {
      sb.append("data: ");
    }
    return sb.toString();
  }

  private void appendAttribute(String fieldName, Object fieldValue, StringBuilder sb) {
    sb.append(fieldName).append(':').append(fieldValue).append('\n');
  }

  @Override
  public boolean equals(@Nullable Object other) {
    return (this == other || (other instanceof ServerSentEvent<?> that &&
            Objects.equals(this.id, that.id) &&
            Objects.equals(this.event, that.event) &&
            Objects.equals(this.retry, that.retry) &&
            Objects.equals(this.comment, that.comment) &&
            ObjectUtils.nullSafeEquals(this.data, that.data)));
  }

  @Override
  public int hashCode() {
    return ObjectUtils.nullSafeHash(this.id, this.event, this.retry, this.comment, this.data);
  }

  @Override
  public String toString() {
    return ToStringBuilder.forInstance(this)
            .append("id", id)
            .append("event", event)
            .append("retry", retry)
            .append("comment", comment)
            .append("data", data)
            .toString();
  }

  /**
   * Return a builder for a {@code SseEvent}.
   *
   * @param <T> the type of data that this event contains
   * @return the builder
   */
  public static <T extends @Nullable Object> Builder<T> builder() {
    return new BuilderImpl<>(null);
  }

  /**
   * Return a builder for a {@code SseEvent}, populated with the given {@linkplain #data() data}.
   *
   * @param <T> the type of data that this event contains
   * @return the builder
   */
  public static <T extends @Nullable Object> Builder<T> builder(T data) {
    return new BuilderImpl<>(data);
  }

  /**
   * A mutable builder for a {@code SseEvent}.
   *
   * @param <T> the type of data that this event contains
   */
  public interface Builder<T extends @Nullable Object> {

    /**
     * Set the value of the {@code id} field.
     *
     * @param id the value of the id field
     * @return {@code this} builder
     */
    Builder<T> id(String id);

    /**
     * Set the value of the {@code event} field.
     *
     * @param event the value of the event field
     * @return {@code this} builder
     */
    Builder<T> event(String event);

    /**
     * Set the value of the {@code retry} field.
     *
     * @param retry the value of the retry field
     * @return {@code this} builder
     */
    Builder<T> retry(Duration retry);

    /**
     * Set SSE comment. If a multi-line comment is provided, it will be turned into multiple
     * SSE comment lines as defined in Server-Sent Events W3C recommendation.
     *
     * @param comment the comment to set
     * @return {@code this} builder
     */
    Builder<T> comment(String comment);

    /**
     * Set the value of the {@code data} field. If the {@code data} argument is a multi-line
     * {@code String}, it will be turned into multiple {@code data} field lines as defined
     * in the Server-Sent Events W3C recommendation. If {@code data} is not a String, it will
     * be {@linkplain infra.http.codec.json.JacksonJsonEncoder encoded} into JSON.
     *
     * @param data the value of the data field
     * @return {@code this} builder
     */
    Builder<T> data(@Nullable T data);

    /**
     * Builds the event.
     *
     * @return the built event
     */
    ServerSentEvent<T> build();
  }

  private static class BuilderImpl<T extends @Nullable Object> implements Builder<T> {

    private @Nullable String id;

    private @Nullable String event;

    private @Nullable Duration retry;

    private @Nullable String comment;

    private @Nullable T data;

    public BuilderImpl(@Nullable T data) {
      this.data = data;
    }

    @Override
    public Builder<T> id(String id) {
      SseUtils.assertNoLineSeparator(id);
      this.id = id;
      return this;
    }

    @Override
    public Builder<T> event(String event) {
      SseUtils.assertNoLineSeparator(event);
      this.event = event;
      return this;
    }

    @Override
    public Builder<T> retry(Duration retry) {
      this.retry = retry;
      return this;
    }

    @Override
    public Builder<T> comment(String comment) {
      this.comment = comment;
      return this;
    }

    @Override
    public Builder<T> data(@Nullable T data) {
      this.data = data;
      return this;
    }

    @Override
    public ServerSentEvent<T> build() {
      return new ServerSentEvent<>(this.id, this.event, this.retry, this.comment, this.data);
    }

  }

}
