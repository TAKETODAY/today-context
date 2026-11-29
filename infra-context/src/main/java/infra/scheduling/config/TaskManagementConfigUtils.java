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

package infra.scheduling.config;

/**
 * Configuration constants for internal sharing across subpackages.
 *
 * @author Juergen Hoeller
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
public abstract class TaskManagementConfigUtils {

  /**
   * The bean name of the internally managed Scheduled annotation processor.
   */
  public static final String SCHEDULED_ANNOTATION_PROCESSOR_BEAN_NAME =
          "infra.scheduling.config.internalScheduledAnnotationProcessor";

  /**
   * The bean name of the internally managed Async annotation processor.
   */
  public static final String ASYNC_ANNOTATION_PROCESSOR_BEAN_NAME =
          "infra.scheduling.config.internalAsyncAnnotationProcessor";

  /**
   * The bean name of the internally managed AspectJ async execution aspect.
   */
  public static final String ASYNC_EXECUTION_ASPECT_BEAN_NAME =
          "infra.scheduling.config.internalAsyncExecutionAspect";

}
