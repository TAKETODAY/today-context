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

package infra.app.config.info;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

import infra.context.properties.ConfigurationProperties;
import infra.core.io.ClassPathResource;
import infra.core.io.Resource;

/**
 * Configuration properties for project information.
 *
 * @author Stephane Nicoll
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
@ConfigurationProperties("project.info")
public class ProjectInfoProperties {

  public final Build build = new Build();

  public final Git git = new Git();

  /**
   * Build specific info properties.
   */
  public static class Build {

    /**
     * Location of the generated build-info.properties file.
     */
    public Resource location = new ClassPathResource("META-INF/build-info.properties");

    /**
     * File encoding.
     */
    public Charset encoding = StandardCharsets.UTF_8;

  }

  /**
   * Git specific info properties.
   */
  public static class Git {

    /**
     * Location of the generated git.properties file.
     */
    public Resource location = new ClassPathResource("git.properties");

    /**
     * File encoding.
     */
    public Charset encoding = StandardCharsets.UTF_8;

  }

}
