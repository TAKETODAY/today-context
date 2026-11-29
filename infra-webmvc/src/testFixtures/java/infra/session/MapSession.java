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

import java.io.Serial;
import java.io.Serializable;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import infra.util.Assert;

/**
 * <p>
 * A {@link Session} implementation that is backed by a {@link java.util.Map}. The
 * defaults for the properties are:
 * </p>
 * <ul>
 * <li>id - a secure random generated id</li>
 * <li>creationTime - the moment the {@link MapSession} was instantiated</li>
 * <li>lastAccessTime - the moment the {@link MapSession} was instantiated</li>
 * <li>maxIdleTime - 30 minutes</li>
 * </ul>
 *
 * <p>
 * This implementation has no synchronization, so it is best to use the copy constructor
 * when working on multiple threads.
 * </p>
 *
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class MapSession extends AbstractSession implements Session, Serializable {

  @Serial
  private static final long serialVersionUID = 1L;

  /**
   * Default {@link #setMaxIdleTime(Duration)} (30 minutes).
   */
  public static final int DEFAULT_MAX_INACTIVE_INTERVAL_SECONDS = 1800;

  private String id;

  private final String originalId;

  private Instant creationTime = Instant.now();

  private Instant lastAccessTime = this.creationTime;

  /**
   * Defaults to 30 minutes.
   */
  private Duration maxIdleTime = Duration.ofSeconds(DEFAULT_MAX_INACTIVE_INTERVAL_SECONDS);

  /**
   * Creates a new instance with a secure randomly generated identifier.
   */
  public MapSession() {
    this(UUID.randomUUID().toString());
  }

  /**
   * Creates a new instance with the specified id. This is preferred to the default
   * constructor when the id is known to prevent unnecessary consumption on entropy
   * which can be slow.
   *
   * @param id the identifier to use
   */
  public MapSession(String id) {
    this(id, new SessionEventDispatcher());
  }

  public MapSession(String id, SessionEventDispatcher eventDispatcher) {
    super(eventDispatcher);
    Assert.notNull(id, "sessionId is required");
    this.id = id;
    this.originalId = id;
  }

  /**
   * Creates a new instance from the provided {@link Session}.
   *
   * @param session the {@link Session} to initialize this {@link Session} with. Cannot
   * be null.
   */
  public MapSession(Session session) {
    super(getEventDispatcher(session));
    this.id = session.getId();
    this.originalId = this.id;
    this.maxIdleTime = session.getMaxIdleTime();
    this.creationTime = session.getCreationTime();
    this.lastAccessTime = session.getLastAccessTime();
    copyAttributeFrom(session);
  }

  static SessionEventDispatcher getEventDispatcher(Session session) {
    Assert.notNull(session, "session is required");
    if (session instanceof AbstractSession mapSession) {
      return mapSession.eventDispatcher;
    }
    else {
      return new SessionEventDispatcher();
    }
  }

  @Override
  public String getId() {
    return id;
  }

  /**
   * Get the original session id.
   *
   * @return the original session id
   * @see #changeSessionId()
   */
  public String getOriginalId() {
    return this.originalId;
  }

  public void start() {
    eventDispatcher.sessionCreated(this);
  }

  @Override
  public String changeSessionId() {
    this.id = generateId();
    return id;
  }

  @Override
  protected void doInvalidate() {
    if (attributes != null) {
      attributes.clear();
    }
  }

  @Override
  public boolean isExpired() {
    return isExpired(Instant.now());
  }

  boolean isExpired(Instant now) {
    if (maxIdleTime.isNegative()) {
      return false;
    }
    return now.minus(maxIdleTime).compareTo(lastAccessTime) >= 0;
  }

  @Override
  public Instant getCreationTime() {
    return creationTime;
  }

  @Override
  public Instant getLastAccessTime() {
    return lastAccessTime;
  }

  @Override
  public void setLastAccessTime(Instant lastAccessTime) {
    this.lastAccessTime = lastAccessTime;
  }

  @Override
  public void setMaxIdleTime(Duration maxIdleTime) {
    this.maxIdleTime = maxIdleTime;
  }

  @Override
  public Duration getMaxIdleTime() {
    return maxIdleTime;
  }

  @Override
  public boolean isNew() {
    return false;
  }

  /**
   * Sets the time that this {@link Session} was created. The default is when the
   * {@link Session} was instantiated.
   *
   * @param creationTime the time that this {@link Session} was created.
   */
  public void setCreationTime(Instant creationTime) {
    this.creationTime = creationTime;
  }

  /**
   * Sets the identifier for this {@link Session}. The id should be a secure random
   * generated value to prevent malicious users from guessing this value. The default is
   * a secure random generated identifier.
   *
   * @param id the identifier for this session.
   */
  public void setId(String id) {
    this.id = id;
  }

  @Override
  public boolean equals(Object obj) {
    return obj == this || (obj instanceof Session session && id.equals(session.getId()));
  }

  @Override
  public int hashCode() {
    return this.id.hashCode();
  }

  private static String generateId() {
    return UUID.randomUUID().toString();
  }
}
