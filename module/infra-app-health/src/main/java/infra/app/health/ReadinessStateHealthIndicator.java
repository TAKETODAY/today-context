/*
 * Copyright 2012-present the original author or authors.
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

package infra.app.health;

import infra.app.health.contributor.HealthIndicator;
import infra.app.health.contributor.Status;
import infra.context.availability.ApplicationAvailability;
import infra.context.availability.AvailabilityState;
import infra.context.availability.ReadinessState;

/**
 * A {@link HealthIndicator} that checks the {@link ReadinessState} of the application.
 *
 * @author Brian Clozel
 * @author Phillip Webb
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
public class ReadinessStateHealthIndicator extends AvailabilityStateHealthIndicator {

  public ReadinessStateHealthIndicator(ApplicationAvailability availability) {
    super(availability, ReadinessState.class, (statusMappings) -> {
      statusMappings.add(ReadinessState.ACCEPTING_TRAFFIC, Status.UP);
      statusMappings.add(ReadinessState.REFUSING_TRAFFIC, Status.OUT_OF_SERVICE);
    });
  }

  @Override
  protected AvailabilityState getState(ApplicationAvailability applicationAvailability) {
    return applicationAvailability.getReadinessState();
  }

}
