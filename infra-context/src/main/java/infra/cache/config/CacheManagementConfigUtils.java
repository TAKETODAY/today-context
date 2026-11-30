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

package infra.cache.config;

/**
 * Configuration constants for internal sharing across subpackages.
 *
 * @author Juergen Hoeller
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public abstract class CacheManagementConfigUtils {

  /**
   * The name of the cache advisor bean.
   */
  public static final String CACHE_ADVISOR_BEAN_NAME =
          "infra.cache.config.internalCacheAdvisor";

  /**
   * The name of the cache aspect bean.
   */
  public static final String CACHE_ASPECT_BEAN_NAME =
          "infra.cache.config.internalCacheAspect";

  /**
   * The name of the JCache advisor bean.
   */
  public static final String JCACHE_ADVISOR_BEAN_NAME =
          "infra.cache.config.internalJCacheAdvisor";

  /**
   * The name of the JCache advisor bean.
   */
  public static final String JCACHE_ASPECT_BEAN_NAME =
          "infra.cache.config.internalJCacheAspect";

}
