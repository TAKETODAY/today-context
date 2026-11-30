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

package infra.util.backoff;

import infra.util.Assert;

/**
 * Implementation of {@link BackOff} that increases the back off period for each
 * retry attempt. When the interval has reached the {@linkplain #setMaxInterval(long)
 * max interval}, it is no longer increased. Stops retrying once the
 * {@linkplain #setMaxElapsedTime(long) max elapsed time} has been reached.
 *
 * <p>Example: The default interval is {@value #DEFAULT_INITIAL_INTERVAL} ms;
 * the default multiplier is {@value #DEFAULT_MULTIPLIER}; and the default max
 * interval is {@value #DEFAULT_MAX_INTERVAL}. For 10 attempts the sequence will be
 * as follows:
 *
 * <pre>
 * request#     back off
 *
 *  1              2000
 *  2              3000
 *  3              4500
 *  4              6750
 *  5             10125
 *  6             15187
 *  7             22780
 *  8             30000
 *  9             30000
 * 10             30000
 * </pre>
 *
 * <p>Note that the default max elapsed time is {@link Long#MAX_VALUE}, and the
 * default maximum number of attempts is {@link Integer#MAX_VALUE}. Use
 * {@link #setMaxElapsedTime(long)} to limit the length of time that an instance
 * should accumulate before returning {@link BackOffExecution#STOP}. Alternatively,
 * use {@link #setMaxAttempts(int)} to limit the number of attempts. The execution
 * stops when either of those two limits is reached.
 *
 * @author Stephane Nicoll
 * @author Gary Russell
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class ExponentialBackOff implements BackOff {

  /**
   * The default initial interval.
   */
  public static final long DEFAULT_INITIAL_INTERVAL = 2000L;

  /**
   * The default jitter value for each interval: {@value} ms.
   */
  public static final long DEFAULT_JITTER = 0;

  /**
   * The default multiplier (increases the interval by 50%).
   */
  public static final double DEFAULT_MULTIPLIER = 1.5;

  /**
   * The default maximum back off time.
   */
  public static final long DEFAULT_MAX_INTERVAL = 30000L;

  /**
   * The default maximum elapsed time.
   */
  public static final long DEFAULT_MAX_ELAPSED_TIME = Long.MAX_VALUE;

  /**
   * The default maximum attempts.
   */
  public static final int DEFAULT_MAX_ATTEMPTS = Integer.MAX_VALUE;

  private long initialInterval = DEFAULT_INITIAL_INTERVAL;

  private long jitter = DEFAULT_JITTER;

  private double multiplier = DEFAULT_MULTIPLIER;

  private long maxInterval = DEFAULT_MAX_INTERVAL;

  private long maxElapsedTime = DEFAULT_MAX_ELAPSED_TIME;

  private int maxAttempts = DEFAULT_MAX_ATTEMPTS;

  /**
   * Create an instance with the default settings.
   *
   * @see #DEFAULT_INITIAL_INTERVAL
   * @see #DEFAULT_JITTER
   * @see #DEFAULT_MULTIPLIER
   * @see #DEFAULT_MAX_INTERVAL
   * @see #DEFAULT_MAX_ELAPSED_TIME
   * @see #DEFAULT_MAX_ATTEMPTS
   */
  public ExponentialBackOff() {

  }

  /**
   * Create an instance with the supplied settings.
   *
   * @param initialInterval the initial interval in milliseconds
   * @param multiplier the multiplier (should be greater than or equal to 1)
   */
  public ExponentialBackOff(long initialInterval, double multiplier) {
    checkMultiplier(multiplier);
    this.initialInterval = initialInterval;
    this.multiplier = multiplier;
  }

  /**
   * The initial interval in milliseconds.
   */
  public void setInitialInterval(long initialInterval) {
    this.initialInterval = initialInterval;
  }

  /**
   * Return the initial interval in milliseconds.
   */
  public long getInitialInterval() {
    return this.initialInterval;
  }

  /**
   * Set the jitter value to apply for each interval, leading to random
   * milliseconds to be subtracted or added and resulting in a value between
   * {@code interval - jitter} and {@code interval + jitter} but never below
   * {@code initialInterval} or above {@code maxInterval}.
   * <p>If a {@code multiplier} is specified, it is applied to the jitter value
   * as well.
   * <p>When {@code initialInterval} is {@code 0} combined with a positive
   * jitter, the interval never grows regardless of any configured multiplier,
   * so the full configured jitter is applied directly as a random interval in
   * the range from {@code 0} to {@code min(jitter, maxInterval)}.
   * @param jitter the jitter value in milliseconds
   */
  public void setJitter(long jitter) {
    Assert.isTrue(jitter >= 0, () -> "Invalid jitter '" + jitter + "': must be >= 0.");
    this.jitter = jitter;
  }

  /**
   * Return the jitter value to apply for each interval in milliseconds.
   */
  public long getJitter() {
    return this.jitter;
  }

  /**
   * Set the value to multiply the current interval by for each attempt.
   * <p>This applies to the {@linkplain #setInitialInterval initial interval}
   * as well as the {@linkplain #setJitter jitter range}.
   * @param multiplier the multiplier (must be greater than or equal to 1)
   */
  public void setMultiplier(double multiplier) {
    checkMultiplier(multiplier);
    this.multiplier = multiplier;
  }

  /**
   * Return the value to multiply the current interval by for each retry attempt.
   */
  public double getMultiplier() {
    return this.multiplier;
  }

  /**
   * The maximum back off time.
   */
  public void setMaxInterval(long maxInterval) {
    this.maxInterval = maxInterval;
  }

  /**
   * Return the maximum back off time.
   */
  public long getMaxInterval() {
    return this.maxInterval;
  }

  /**
   * The maximum elapsed time in milliseconds after which a call to
   * {@link BackOffExecution#nextBackOff()} returns {@link BackOffExecution#STOP}.
   *
   * @param maxElapsedTime the maximum elapsed time
   * @see #setMaxAttempts(int)
   */
  public void setMaxElapsedTime(long maxElapsedTime) {
    this.maxElapsedTime = maxElapsedTime;
  }

  /**
   * Return the maximum elapsed time in milliseconds after which a call to
   * {@link BackOffExecution#nextBackOff()} returns {@link BackOffExecution#STOP}.
   *
   * @return the maximum elapsed time
   * @see #getMaxAttempts()
   */
  public long getMaxElapsedTime() {
    return this.maxElapsedTime;
  }

  /**
   * The maximum number of attempts after which a call to
   * {@link BackOffExecution#nextBackOff()} returns {@link BackOffExecution#STOP}.
   *
   * @param maxAttempts the maximum number of attempts
   * @see #setMaxElapsedTime(long)
   */
  public void setMaxAttempts(int maxAttempts) {
    this.maxAttempts = maxAttempts;
  }

  /**
   * Return the maximum number of attempts after which a call to
   * {@link BackOffExecution#nextBackOff()} returns {@link BackOffExecution#STOP}.
   *
   * @return the maximum number of attempts
   * @see #getMaxElapsedTime()
   */
  public int getMaxAttempts() {
    return this.maxAttempts;
  }

  @Override
  public BackOffExecution start() {
    return new ExponentialBackOffExecution();
  }

  private void checkMultiplier(double multiplier) {
    if (multiplier < 1) {
      throw new IllegalArgumentException("Invalid multiplier '%s'. Should be greater than or equal to 1. A multiplier of 1 is equivalent to a fixed interval."
              .formatted(multiplier));
    }
  }

  private final class ExponentialBackOffExecution implements BackOffExecution {

    private long currentInterval = -1;

    private long currentElapsedTime = 0;

    private int attempts;

    @Override
    public long nextBackOff() {
      if (this.currentElapsedTime >= getMaxElapsedTime()
              || this.attempts >= getMaxAttempts()) {
        return STOP;
      }

      long nextInterval = computeNextInterval();
      this.currentElapsedTime += nextInterval;
      this.attempts++;
      return nextInterval;
    }

    private long computeNextInterval() {
      long maxInterval = getMaxInterval();
      long nextInterval;
      if (this.currentInterval < 0) {
        nextInterval = getInitialInterval();
      }
      else if (this.currentInterval >= maxInterval) {
        nextInterval = maxInterval;
      }
      else {
        nextInterval = Math.min((long) (this.currentInterval * getMultiplier()), maxInterval);
      }
      this.currentInterval = nextInterval;
      return Math.min(applyJitter(nextInterval), maxInterval);
    }

    private long applyJitter(long interval) {
      long jitter = getJitter();
      if (jitter > 0) {
        long initialInterval = getInitialInterval();
        // With a zero initial interval, keep the scale at its baseline of 1.
        long applicableJitter = (long) (jitter * (initialInterval > 0 ? ((double) interval / initialInterval) : 1));
        long min = Math.max(interval - applicableJitter, initialInterval);
        long max = Math.min(interval + applicableJitter, getMaxInterval());
        return min + (long) (Math.random() * (max - min));
      }
      return interval;
    }

    @Override
    public String toString() {
      return "ExponentialBackOff{currentInterval=%s, multiplier=%s}"
              .formatted(this.currentInterval < 0 ? "n/a" : this.currentInterval + "ms", getMultiplier());
    }
  }

}
