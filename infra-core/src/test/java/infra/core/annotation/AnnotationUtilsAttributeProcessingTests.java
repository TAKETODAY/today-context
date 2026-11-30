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

package infra.core.annotation;

import org.junit.jupiter.api.Test;

import java.lang.annotation.Annotation;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.reflect.AnnotatedElement;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

class AnnotationUtilsAttributeProcessingTests {

  @Test
  void registersNestedDefaultsWithoutOverwritingExplicitAttributes() {
    var attributes = new AnnotationAttributes(DefaultSettings.class);
    attributes.put("name", "explicit");

    AnnotationUtils.registerDefaultValues(attributes);
    AnnotationUtils.postProcessAnnotationAttributes(null, attributes, true);

    assertThat(attributes.getString("name")).isEqualTo("explicit");
    assertThat(attributes.getAnnotation("nested").getString("value")).isEqualTo("sample");
    assertThat(attributes.getString("type")).isEqualTo(String.class.getName());
    assertThat(attributes.getStringArray("types")).containsExactly(Integer.class.getName(), Long.class.getName());
  }

  @Test
  void leavesUnspecifiedRequiredAttributesAndUntypedMapsUntouched() {
    var required = new AnnotationAttributes(RequiredSetting.class);
    AnnotationUtils.registerDefaultValues(required);
    AnnotationUtils.postProcessAnnotationAttributes(null, required, false);
    assertThat(required).isEmpty();

    var untyped = new AnnotationAttributes();
    untyped.put("value", "manual");
    AnnotationUtils.postProcessAnnotationAttributes(null, untyped, true);
    assertThat(untyped).containsOnlyKeys("value").containsEntry("value", "manual");
    AnnotationUtils.postProcessAnnotationAttributes(null, null, true);
  }

  @Test
  void readsDirectAnnotationsAndTheirMetaAnnotations() throws Exception {
    Annotation[] classAnnotations = AnnotationUtils.getAnnotations(AnnotatedSample.class);
    Annotation[] methodAnnotations = AnnotationUtils.getAnnotations(AnnotatedSample.class.getDeclaredMethod("sample"));
    var original = AnnotatedSample.class.getAnnotation(DefaultSettings.class);

    assertThat(classAnnotations).containsExactly(original);
    assertThat(methodAnnotations).extracting(Annotation::annotationType).containsExactly(DefaultSettings.class);
    assertThat(AnnotationUtils.getAnnotation(original, DefaultSettings.class)).isEqualTo(original);
    assertThat(AnnotationUtils.getAnnotationAttributes(original, true)).containsEntry("type", String.class.getName());
    assertThat(AnnotationUtils.getAnnotationAttributes(original, false, true).getAnnotation("nested").getString("value"))
            .isEqualTo("sample");
    assertThat(AnnotationUtils.isInJavaLangAnnotationPackage(Retention.class.getName())).isTrue();
    assertThat(AnnotationUtils.isCandidateClass(AnnotatedSample.class, null, DefaultSettings.class)).isTrue();
    assertThat(AnnotationUtils.findAnnotationDeclaringClassForTypes(List.of(DefaultSettings.class), null)).isNull();
  }

  @Test
  void returnsNoAnnotationsWhenAnElementCannotResolveItsAnnotationTypes() {
    var element = mock(AnnotatedElement.class);
    given(element.getAnnotations()).willThrow(new TypeNotPresentException("example.OptionalType", null));

    assertThat(AnnotationUtils.getAnnotations(element)).isNull();
  }

  @Retention(RetentionPolicy.RUNTIME)
  public @interface DefaultSettings {
    String name() default "default";

    Class<?> type() default String.class;

    Class<?>[] types() default { Integer.class, Long.class };

    RequiredSetting nested() default @RequiredSetting("sample");
  }

  @Retention(RetentionPolicy.RUNTIME)
  public @interface RequiredSetting {
    String value();
  }

  @DefaultSettings
  private static class AnnotatedSample {
    @DefaultSettings
    void sample() { }
  }

}
