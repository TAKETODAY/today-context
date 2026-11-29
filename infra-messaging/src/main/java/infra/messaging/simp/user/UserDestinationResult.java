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

package infra.messaging.simp.user;

import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.Set;

import infra.util.Assert;

/**
 * Contains the result from parsing a "user" destination from a source message
 * and translating it to target destinations (one per active user session).
 *
 * @author Rossen Stoyanchev
 * @see UserDestinationResolver
 * @since 1.0
 */
public class UserDestinationResult {

  private final String sourceDestination;

  private final Set<String> targetDestinations;

  private final String subscribeDestination;

  private final @Nullable String user;

  private final Set<String> sessionIds;

  /**
   * Main constructor.
   */
  public UserDestinationResult(
          String sourceDestination, Set<String> targetDestinations,
          String subscribeDestination, @Nullable String user) {

    this(sourceDestination, targetDestinations, subscribeDestination, user, null);
  }

  /**
   * Additional constructor with the session id for each targetDestination.
   *
   */
  public UserDestinationResult(
          String sourceDestination, Set<String> targetDestinations,
          String subscribeDestination, @Nullable String user, @Nullable Set<String> sessionIds) {

    Assert.notNull(sourceDestination, "'sourceDestination' is required");
    Assert.notNull(targetDestinations, "'targetDestinations' is required");
    Assert.notNull(subscribeDestination, "'subscribeDestination' is required");

    this.sourceDestination = sourceDestination;
    this.targetDestinations = targetDestinations;
    this.subscribeDestination = subscribeDestination;
    this.user = user;
    this.sessionIds = (sessionIds != null ? sessionIds : Collections.emptySet());
  }

  /**
   * The "user" destination from the source message. This may look like
   * "/user/queue/position-updates" when subscribing or
   * "/user/{username}/queue/position-updates" when sending a message.
   *
   * @return the "user" destination, never {@code null}.
   */
  public String getSourceDestination() {
    return this.sourceDestination;
  }

  /**
   * The target destinations that the source destination was translated to,
   * one per active user session, for example, "/queue/position-updates-useri9oqdfzo".
   *
   * @return the target destinations, never {@code null} but possibly an empty
   * set if there are no active sessions for the user.
   */
  public Set<String> getTargetDestinations() {
    return this.targetDestinations;
  }

  /**
   * The user destination in the form expected when a client subscribes, for example,
   * "/user/queue/position-updates".
   *
   * @return the subscribe form of the "user" destination, never {@code null}.
   */
  public String getSubscribeDestination() {
    return this.subscribeDestination;
  }

  /**
   * The user for this user destination.
   *
   * @return the user name or {@code null} if we have a session id only such as
   * when the user is not authenticated; in such cases it is possible to use
   * sessionId in place of a user name thus removing the need for a user-to-session
   * lookup via {@link SimpUserRegistry}.
   */
  public @Nullable String getUser() {
    return this.user;
  }

  /**
   * Return the session id for the targetDestination.
   */
  public Set<String> getSessionIds() {
    return this.sessionIds;
  }

  @Override
  public String toString() {
    return "UserDestinationResult [source=" + this.sourceDestination + ", target=" + this.targetDestinations +
            ", subscribeDestination=" + this.subscribeDestination + ", user=" + this.user + "]";
  }

}
