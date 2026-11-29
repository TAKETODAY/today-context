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

package infra.mariadb4j.config;

import org.jspecify.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;

import javax.sql.DataSource;

import infra.context.annotation.EnableRequiredBy;
import infra.context.annotation.RequiredBy;
import infra.context.annotation.config.DisableDIAutoConfiguration;
import infra.context.condition.ConditionalOnBooleanProperty;
import infra.context.condition.ConditionalOnMissingBean;
import infra.context.properties.EnableConfigurationProperties;
import infra.core.ApplicationTemp;
import infra.core.io.PatternResourceLoader;
import infra.jdbc.config.DataSourceAutoConfiguration;
import infra.jdbc.config.DataSourceProperties;
import infra.mariadb4j.DBConfigurationBuilder;
import infra.mariadb4j.MariaDB;
import infra.mariadb4j.MariaDB4jLifecycle;
import infra.stereotype.Component;
import infra.util.PropertyMapper;
import infra.util.StringUtils;

/**
 * Auto-configuration for MariaDB4j embedded database.
 * <p>
 * This configuration sets up an embedded MariaDB instance using MariaDB4j,
 * along with the necessary {@link javax.sql.DataSource} bean for database access.
 * It is enabled when the relevant properties are configured and no existing
 * {@link MariaDB} bean is present.
 *
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
@EnableRequiredBy
@DisableDIAutoConfiguration(before = DataSourceAutoConfiguration.class)
@ConditionalOnBooleanProperty(name = "mariadb4j.enabled", matchIfMissing = true)
@EnableConfigurationProperties({ DataSourceProperties.class, MariaDB4jProperties.class })
public final class MariaDB4jAutoConfiguration {

  @Component
  @ConditionalOnMissingBean
  @RequiredBy(types = DataSource.class)
  public static MariaDB mariadb(MariaDB4jProperties properties,
          PatternResourceLoader resourceLoader, @Nullable ApplicationTemp applicationTemp) throws IOException {
    if (applicationTemp == null) {
      applicationTemp = ApplicationTemp.instance;
    }

    Path basePath = applicationTemp.getDir("mariaDB4j");
    DBConfigurationBuilder builder = DBConfigurationBuilder.newBuilder()
            .resourceLoader(resourceLoader);

    PropertyMapper mapper = PropertyMapper.get();
    mapper.from(properties.port).to(builder::setPort);
    mapper.from(properties.socket).to(builder::setSocket);
    mapper.from(properties.unpack).to(builder::setUnpackingFromClasspath);
    mapper.from(properties.defaultCharset).to(builder::setDefaultCharacterSet);
    mapper.from(properties.osUser).to(osUser -> builder.addArg("--user=" + osUser));
    mapper.from(properties.tmpDir).orFrom(() -> basePath.resolve("tmp").toString()).to(builder::setTmpDir);
    mapper.from(properties.dataDir).as(File::new).orFrom(() -> basePath.resolve("data").toFile()).to(builder::setDataDir);
    mapper.from(properties.libDir).as(File::new).to(builder::setLibDir);
    mapper.from(properties.baseDir).as(File::new).orFrom(basePath::toFile).to(builder::setBaseDir);

    MariaDB mariaDB = MariaDB.newEmbeddedDB(builder.build());
    mariaDB.start();

    if (StringUtils.hasText(properties.createDatabase)) {
      mariaDB.createDB(properties.createDatabase);
    }

    if (StringUtils.hasText(properties.scriptResource)) {
      mariaDB.source(properties.scriptResource);
    }
    return mariaDB;
  }

  @Component
  public static MariaDB4jLifecycle mariaDB4jLifecycle(MariaDB mariaDB4j) {
    return new MariaDB4jLifecycle(mariaDB4j);
  }

}
