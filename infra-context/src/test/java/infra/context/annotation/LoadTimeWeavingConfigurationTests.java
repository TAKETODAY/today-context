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

package infra.context.annotation;

import org.junit.jupiter.api.Test;

import java.lang.instrument.ClassFileTransformer;

import infra.context.weaving.DefaultContextLoadTimeWeaver;
import infra.core.type.AnnotationMetadata;
import infra.instrument.classloading.LoadTimeWeaver;
import infra.instrument.classloading.ResourceOverridingShadowingClassLoader;
import infra.instrument.classloading.SimpleInstrumentableClassLoader;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

class LoadTimeWeavingConfigurationTests {

  private final LoadTimeWeavingConfiguration configuration = new LoadTimeWeavingConfiguration();

  @Test
  void requiresBeanClassLoader() {
    assertThatIllegalStateException().isThrownBy(configuration::loadTimeWeaver).withMessage("No ClassLoader set");
  }

  @Test
  void rejectsImportingClassWithoutEnableLoadTimeWeaving() {
    AnnotationMetadata metadata = AnnotationMetadata.introspect(getClass());

    assertThatIllegalArgumentException().isThrownBy(() -> configuration.setImportMetadata(metadata))
            .withMessage("@EnableLoadTimeWeaving is not present on importing class " + metadata.getClassName());
  }

  @Test
  void fallsBackToDefaultWeaverWhenConfigurerSuppliesNone() {
    ClassLoader loader = new SimpleInstrumentableClassLoader(getClass().getClassLoader());
    configuration.setBeanClassLoader(loader);
    configuration.setLoadTimeWeavingConfigurer(() -> null);

    LoadTimeWeaver weaver = configuration.loadTimeWeaver();

    assertThat(weaver).isInstanceOf(DefaultContextLoadTimeWeaver.class);
    assertThat(weaver.getInstrumentableClassLoader()).isSameAs(loader);
  }

  @Test
  void autodetectRegistersTransformerWhenAspectJConfigurationIsPresent() {
    var loader = new ResourceOverridingShadowingClassLoader(getClass().getClassLoader());
    loader.override("META-INF/aop.xml", "infra/context/annotation/EnableLoadTimeWeavingTests-aop.xml");
    LoadTimeWeaver weaver = mock(LoadTimeWeaver.class);
    configuration.setBeanClassLoader(loader);
    configuration.setLoadTimeWeavingConfigurer(() -> weaver);
    configuration.setImportMetadata(AnnotationMetadata.introspect(Autodetect.class));

    assertThat(configuration.loadTimeWeaver()).isSameAs(weaver);
    then(weaver).should().addTransformer(isA(ClassFileTransformer.class));
  }

  @EnableLoadTimeWeaving(aspectjWeaving = EnableLoadTimeWeaving.AspectJWeaving.AUTODETECT)
  static class Autodetect {
  }

}
