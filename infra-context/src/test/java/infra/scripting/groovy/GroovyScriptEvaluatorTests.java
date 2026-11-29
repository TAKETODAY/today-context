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

package infra.scripting.groovy;

import org.codehaus.groovy.control.CompilationFailedException;
import org.codehaus.groovy.control.CompilerConfiguration;
import org.codehaus.groovy.control.customizers.ImportCustomizer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import infra.core.io.ClassPathResource;
import infra.scripting.ScriptCompilationException;
import infra.scripting.ScriptEvaluator;
import infra.scripting.ScriptSource;
import infra.scripting.support.ResourceScriptSource;
import infra.scripting.support.StandardScriptEvaluator;
import infra.scripting.support.StaticScriptSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/**
 * @author Juergen Hoeller
 */
public class GroovyScriptEvaluatorTests {

  @Test
  void evaluatesWithAnExplicitClassLoaderAndCompilerConfiguration() {
    ClassLoader loader = getClass().getClassLoader();
    var evaluator = new GroovyScriptEvaluator(loader);
    var configuration = new CompilerConfiguration();
    evaluator.setCompilerConfiguration(configuration);
    evaluator.setBeanClassLoader(loader);

    assertThat(evaluator.getCompilerConfiguration()).isSameAs(configuration);
    assertThat(evaluator.evaluate(new StaticScriptSource("return 3 * 2"))).isEqualTo(6);
  }

  @Test
  void reportsTheScriptSourceForReadAndCompilationFailures() throws Exception {
    var evaluator = new GroovyScriptEvaluator();
    var unreadable = mock(ScriptSource.class);
    var failure = new IOException("script unavailable");
    given(unreadable.getScriptAsString()).willThrow(failure);
    var invalid = new StaticScriptSource("def broken = (");

    assertThatExceptionOfType(ScriptCompilationException.class).isThrownBy(() -> evaluator.evaluate(unreadable))
            .withMessageContaining("Cannot access Groovy script").withCause(failure)
            .satisfies(ex -> assertThat(ex.getScriptSource()).isSameAs(unreadable));
    assertThatExceptionOfType(ScriptCompilationException.class).isThrownBy(() -> evaluator.evaluate(invalid))
            .withCauseInstanceOf(CompilationFailedException.class)
            .satisfies(ex -> assertThat(ex.getScriptSource()).isSameAs(invalid));
  }

  @Test
  public void testGroovyScriptFromString() {
    GroovyScriptEvaluator evaluator = new GroovyScriptEvaluator();
    evaluator.setCompilerConfiguration(null);
    Object result = evaluator.evaluate(new StaticScriptSource("return 3 * 2"));
    assertThat(result).isEqualTo(6);
  }

  @Test
  public void testGroovyScriptFromFile() {
    ScriptEvaluator evaluator = new GroovyScriptEvaluator();
    Object result = evaluator.evaluate(new ResourceScriptSource(new ClassPathResource("simple.groovy", getClass())));
    assertThat(result).isEqualTo(6);
  }

  @Test
  public void testGroovyScriptWithArguments() {
    ScriptEvaluator evaluator = new GroovyScriptEvaluator();
    Map<String, Object> arguments = new HashMap<>();
    arguments.put("a", 3);
    arguments.put("b", 2);
    Object result = evaluator.evaluate(new StaticScriptSource("return a * b"), arguments);
    assertThat(result).isEqualTo(6);
  }

  @Test
  public void testGroovyScriptWithCompilerConfiguration() {
    GroovyScriptEvaluator evaluator = new GroovyScriptEvaluator();
    MyBytecodeProcessor processor = new MyBytecodeProcessor();
    evaluator.getCompilerConfiguration().setBytecodePostprocessor(processor);
    Object result = evaluator.evaluate(new StaticScriptSource("return 3 * 2"));
    assertThat(result).isEqualTo(6);
    assertThat(processor.processed.contains("Script1")).isTrue();
  }

  @Test
  public void testGroovyScriptWithImportCustomizer() {
    GroovyScriptEvaluator evaluator = new GroovyScriptEvaluator();
    ImportCustomizer importCustomizer = new ImportCustomizer();
    importCustomizer.addStarImports("infra.util");
    evaluator.setCompilationCustomizers(importCustomizer);
    Object result = evaluator.evaluate(new StaticScriptSource("return ResourceUtils.JAR_ENTRY_URL_PREFIX"));
    assertThat(result).isEqualTo("jar:file:");
  }

  @Test
  public void testGroovyScriptFromStringUsingJsr223() {
    StandardScriptEvaluator evaluator = new StandardScriptEvaluator();
    evaluator.setEngineName("");
    evaluator.setLanguage("Groovy");
    Object result = evaluator.evaluate(new StaticScriptSource("return 3 * 2"));
    assertThat(result).isEqualTo(6);
  }

  @Test
  public void testGroovyScriptFromFileUsingJsr223() {
    ScriptEvaluator evaluator = new StandardScriptEvaluator();
    Object result = evaluator.evaluate(new ResourceScriptSource(new ClassPathResource("simple.groovy", getClass())));
    assertThat(result).isEqualTo(6);
  }

  @Test
  public void testGroovyScriptWithArgumentsUsingJsr223() {
    StandardScriptEvaluator evaluator = new StandardScriptEvaluator();
    evaluator.setLanguage("Groovy");
    Map<String, Object> arguments = new HashMap<>();
    arguments.put("a", 3);
    arguments.put("b", 2);
    Object result = evaluator.evaluate(new StaticScriptSource("return a * b"), arguments);
    assertThat(result).isEqualTo(6);
  }

}
