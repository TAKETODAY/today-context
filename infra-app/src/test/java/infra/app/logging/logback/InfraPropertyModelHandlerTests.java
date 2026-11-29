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

package infra.app.logging.logback;

import org.junit.jupiter.api.Test;

import java.util.Map;

import ch.qos.logback.core.ContextBase;
import ch.qos.logback.core.model.processor.ModelHandlerException;
import ch.qos.logback.core.model.processor.ModelInterpretationContext;
import ch.qos.logback.core.status.Status;
import infra.core.env.MapPropertySource;
import infra.core.env.StandardEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

class InfraPropertyModelHandlerTests {

  private final ContextBase context = new ContextBase();

  private final ModelInterpretationContext interpretationContext = new ModelInterpretationContext(this.context);

  @Test
  void writesEnvironmentValuesAndDefaultsInTheRequestedScope() throws ModelHandlerException {
    var environment = new StandardEnvironment();
    environment.getPropertySources().addFirst(new MapPropertySource("test", Map.of("app.region", "east")));
    var handler = new InfraPropertyModelHandler(this.context, environment);

    handler.handle(this.interpretationContext, property("region", "app.region", "context"));
    handler.handle(this.interpretationContext, property("zone", "app.unknown-zone", "local"));

    assertThat(this.context.getProperty("region")).isEqualTo("east");
    assertThat(this.interpretationContext.getProperty("zone")).isEqualTo("fallback");
    assertThat(this.context.getProperty("zone")).isNull();
  }

  @Test
  void fallsBackAndWarnsWhenNoEnvironmentIsAvailable() throws ModelHandlerException {
    var handler = new InfraPropertyModelHandler(this.context, null);

    handler.handle(this.interpretationContext, property("region", "app.region", "local"));

    assertThat(this.interpretationContext.getProperty("region")).isEqualTo("fallback");
    assertThat(this.context.getStatusManager().getCopyOfStatusList())
            .anySatisfy(status -> {
              assertThat(status.getLevel()).isEqualTo(Status.WARN);
              assertThat(status.getMessage()).contains("No Infra environment available", "app.region");
            });
  }

  @Test
  void reportsMissingRequiredAttributes() throws ModelHandlerException {
    var handler = new InfraPropertyModelHandler(this.context, null);

    handler.handle(this.interpretationContext, property("region", "", "local"));

    assertThat(this.context.getStatusManager().getCopyOfStatusList())
            .anySatisfy(status -> {
              assertThat(status.getLevel()).isEqualTo(Status.ERROR);
              assertThat(status.getMessage()).contains("\"name\" and \"source\" attributes");
            });
  }

  private static InfraPropertyModel property(String name, String source, String scope) {
    var model = new InfraPropertyModel();
    model.setName(name);
    model.setSource(source);
    model.setScope(scope);
    model.setDefaultValue("fallback");
    return model;
  }
}
