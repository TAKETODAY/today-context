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

package infra.session;

import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import infra.core.AttributeAccessor;

/**
 * Main contract for using a server-side session that provides access to session
 * attributes across HTTP requests.
 *
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @see AttributeBindingListener
 * @since 1.0
 */
public interface Session extends AttributeAccessor {

  /**
   * returns this session's id
   */
  String getId();

  /**
   * Generate a new id for the session and update the underlying session
   * storage to reflect the new id. After a successful call {@link #getId()}
   * reflects the new session id.
   */
  String changeSessionId();

  /**
   * Invalidate the current session and clear session storage.
   */
  void invalidate();

  /**
   * Return {@code true} if the session expired after {@link #getMaxIdleTime()
   * maxIdleTime} elapsed.
   * <p>Typically expiration checks should be automatically made when a session
   * is accessed, a new {@code Session} instance created if necessary, at
   * the start of request processing so that applications don't have to worry
   * about expired session by default.
   */
  boolean isExpired();

  /**
   * Return the time when the session was created.
   */
  Instant getCreationTime();

  /**
   * Return the last time of session access as a result of user activity such
   * as an HTTP request. Together with {@link #getMaxIdleTime()
   * maxIdleTimeInSeconds} this helps to determine when a session is
   * {@link #isExpired() expired}.
   */
  Instant getLastAccessTime();

  /**
   * Sets the last accessed time.
   *
   * @param lastAccessTime the last accessed time
   */
  void setLastAccessTime(Instant lastAccessTime);

  /**
   * Configure the max amount of time that may elapse after the
   * {@link #getLastAccessTime() lastAccessTime} before a session is considered
   * expired. A negative value indicates the session should not expire.
   */
  void setMaxIdleTime(Duration maxIdleTime);

  /**
   * Return the maximum time after the {@link #getLastAccessTime()
   * lastAccessTime} before a session expires. A negative time indicates the
   * session doesn't expire.
   */
  Duration getMaxIdleTime();

  /**
   * Returns {@code true} if the client does not yet know about the session,
   * or if the client chooses not to join the session. For example, if the
   * server uses only cookie-based sessions and the client has disabled cookies,
   * the session will be considered new on each request.
   *
   * @return {@code true} if the session is new to the client
   */
  boolean isNew();

  // attribute

  /**
   * Binds an object to this session, using the name specified.
   * If an object of the same name is already bound to the session,
   * the object is replaced.
   *
   * <p>
   * After this method executes, and if the new object implements
   * <code>AttributeBindingListener</code>, the container calls
   * <code>AttributeBindingListener.valueBound</code>. The container
   * then notifies any <code>SessionAttributeListener</code>s
   * in the web application.
   *
   * <p>
   * If an object was already bound to this session of this name that
   * implements <code>AttributeBindingListener</code>, its <code>
   * AttributeBindingListener.valueUnbound</code> method is called.
   *
   * <p>
   * If the value passed in is null, this has the same effect as calling
   * <code>removeAttribute()</code>.
   *
   * @param name the name to which the object is bound; cannot be null
   * @param value the object to be bound
   */
  @Override
  void setAttribute(String name, @Nullable Object value);

  /**
   * Returns the object bound with the specified name in this session,
   * or <code>null</code> if no object is bound under the name.
   *
   * @param name a string specifying the name of the object
   * @return the object with the specified name
   */
  @Override
  @Nullable
  Object getAttribute(String name);

  /**
   * Removes the object bound with the specified name from this session.
   * If the session does not have an object bound with the specified name,
   * this method does nothing.
   *
   * <p>
   * After this method executes, and if the object implements <code>
   * AttributeBindingListener</code>, the container calls <code>
   * AttributeBindingListener.valueUnbound </code>. The container
   * then notifies any <code>SessionAttributeListener</code>s
   * in the web application.
   *
   * @param name the name of the object to remove from this session
   */
  @Nullable
  @Override
  Object removeAttribute(String name);

  /**
   * Return {@code true} if the attribute identified by {@code name} exists.
   * Otherwise return {@code false}.
   *
   * @param name the unique attribute key
   */
  boolean hasAttribute(String name);

  /**
   * Return the names of all attributes.
   */
  @Override
  String[] getAttributeNames();

  /**
   * Return the names Iterator.
   *
   * @see #getAttributeNames()
   */
  @Override
  Iterable<String> attributeNames();

  /**
   * Returns {@code true} if this map contains no key-value mappings.
   *
   * @return {@code true} if this map contains no key-value mappings
   */
  @Override
  boolean hasAttributes();

  /**
   * Return attributes map
   *
   * @return attributes map
   */
  @Override
  Map<String, Object> getAttributes();

}
