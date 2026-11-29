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

package infra.test.context;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import infra.context.annotation.PropertySource;

/**
 * Indicates that attributes from a test annotation should be mapped into a
 * {@link PropertySource @PropertySource}. Can be used at the type level, or on individual
 * attributes. For example, the following annotation declaration: <pre>{@code
 * @Retention(RUNTIME)
 * @PropertyMapping("my.example")
 * public @interface Example {
 *
 *   String name();
 *
 * }
 * }</pre> When used on a test class as follows: <pre>{@code
 * @Example(name = "Infra")
 * public class MyTest {
 * }
 * }</pre> will result in a {@literal my.example.name} property being added with the value
 * {@literal "Infra"}.
 * <p>
 *
 * @author Phillip Webb
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @see AnnotationsPropertySource
 * @see TestPropertySource
 * @since 1.0
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ ElementType.TYPE, ElementType.METHOD })
@Documented
public @interface PropertyMapping {

  /**
   * Defines the property mapping. When used at the type-level, this value will be used
   * as a prefix for all mapped attributes. When used on an attribute, the value
   * overrides the generated (kebab case) name.
   *
   * @return the property mapping
   */
  String value() default "";

  /**
   * Determines if mapping should be skipped. When specified at the type-level indicates
   * if skipping should occur by default or not. When used at the attribute-level,
   * overrides the type-level default.
   *
   * @return if mapping should be skipped
   */
  Skip skip() default Skip.NO;

  /**
   * Controls when mapping is skipped.
   */
  enum Skip {

    /**
     * Skip mapping the property.
     */
    YES,

    /**
     * Skip mapping the property when the default attribute value is specified.
     */
    ON_DEFAULT_VALUE,

    /**
     * Don't skip mapping the property.
     */
    NO

  }

}
