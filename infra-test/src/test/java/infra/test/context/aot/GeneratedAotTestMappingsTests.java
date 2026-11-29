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

package infra.test.context.aot;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

import java.util.Map;

import infra.aot.AotDetector;
import infra.aot.generate.DefaultGenerationContext;
import infra.aot.generate.InMemoryGeneratedFiles;
import infra.aot.generate.NameGenerator;
import infra.aot.test.generate.CompilerFiles;
import infra.context.ApplicationContextInitializer;
import infra.context.ConfigurableApplicationContext;
import infra.core.test.tools.TestCompiler;
import infra.javapoet.ClassName;
import infra.util.MultiValueMap;

import static org.assertj.core.api.Assertions.assertThat;

@ResourceLock(Resources.SYSTEM_PROPERTIES)
public class GeneratedAotTestMappingsTests {

  @Test
  void loadsGeneratedInitializerMappingsAndAttributesAtRuntime() {
    var generatedFiles = new InMemoryGeneratedFiles();
    var initializers = new DefaultGenerationContext(new NameGenerator(ClassName.get(AotTestContextInitializers.class)), generatedFiles);
    MultiValueMap<ClassName, Class<?>> mappings = MultiValueMap.forLinkedHashMap();
    mappings.add(ClassName.get(SampleInitializer.class), getClass());
    new AotTestContextInitializersCodeGenerator(mappings, initializers.getGeneratedClasses());
    initializers.writeGeneratedContent();

    var attributes = new DefaultGenerationContext(new NameGenerator(ClassName.get(AotTestAttributes.class)), generatedFiles);
    new AotTestAttributesCodeGenerator(Map.of("sample", "generated"), attributes.getGeneratedClasses());
    attributes.writeGeneratedContent();

    TestCompiler.forSystem().with(CompilerFiles.from(generatedFiles)).compile(compiled -> {
      String previous = System.setProperty(AotDetector.AOT_ENABLED, "true");
      AotTestContextInitializersFactory.reset();
      AotTestAttributesFactory.reset();
      try {
        var runtime = new AotTestContextInitializers();
        assertThat(runtime.isSupportedTestClass(getClass())).isTrue();
        assertThat(runtime.getContextInitializer(getClass())).isInstanceOf(SampleInitializer.class);
        assertThat(runtime.getContextInitializerClass(getClass())).isEqualTo(SampleInitializer.class);
        assertThat(runtime.isSupportedTestClass(String.class)).isFalse();
        assertThat(AotTestAttributes.getInstance().getString("sample")).isEqualTo("generated");
      }
      finally {
        if (previous != null) {
          System.setProperty(AotDetector.AOT_ENABLED, previous);
        }
        else {
          System.clearProperty(AotDetector.AOT_ENABLED);
        }
        AotTestContextInitializersFactory.reset();
        AotTestAttributesFactory.reset();
      }
    });
  }

  /** Initializer referenced by the generated mappings. */
  public static class SampleInitializer implements ApplicationContextInitializer {

    @Override
    public void initialize(ConfigurableApplicationContext applicationContext) {
    }
  }
}
