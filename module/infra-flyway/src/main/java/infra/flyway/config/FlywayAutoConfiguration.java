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

package infra.flyway.config;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.flywaydb.core.api.callback.Callback;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.flywaydb.core.api.migration.JavaMigration;
import org.flywaydb.core.extensibility.ConfigurationExtension;
import org.flywaydb.database.oracle.OracleConfigurationExtension;
import org.flywaydb.database.postgresql.PostgreSQLConfigurationExtension;
import org.flywaydb.database.sqlserver.SQLServerConfigurationExtension;
import org.jspecify.annotations.Nullable;

import java.sql.DatabaseMetaData;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

import javax.sql.DataSource;

import infra.aot.hint.RuntimeHints;
import infra.aot.hint.RuntimeHintsRegistrar;
import infra.beans.factory.ObjectProvider;
import infra.context.annotation.Conditional;
import infra.context.annotation.Configuration;
import infra.context.annotation.Import;
import infra.context.annotation.ImportRuntimeHints;
import infra.context.annotation.config.DisableDIAutoConfiguration;
import infra.context.annotation.config.EnableAutoConfiguration;
import infra.context.condition.AnyNestedCondition;
import infra.context.condition.ConditionalOnBean;
import infra.context.condition.ConditionalOnBooleanProperty;
import infra.context.condition.ConditionalOnClass;
import infra.context.condition.ConditionalOnMissingBean;
import infra.context.condition.ConditionalOnProperty;
import infra.context.properties.ConfigurationPropertiesBinding;
import infra.context.properties.EnableConfigurationProperties;
import infra.core.Ordered;
import infra.core.TypeDescriptor;
import infra.core.annotation.Order;
import infra.core.conversion.GenericConverter;
import infra.core.io.ResourceLoader;
import infra.flyway.config.FlywayProperties.Oracle;
import infra.jdbc.config.DataSourceAutoConfiguration;
import infra.jdbc.config.DataSourceBuilder;
import infra.jdbc.config.DatabaseDriver;
import infra.jdbc.config.JdbcConnectionDetails;
import infra.jdbc.datasource.SimpleDriverDataSource;
import infra.jdbc.support.JdbcUtils;
import infra.jdbc.support.MetaDataAccessException;
import infra.util.Assert;
import infra.sql.init.dependency.DatabaseInitializationDependencyConfigurer;
import infra.stereotype.Component;
import infra.util.CollectionUtils;
import infra.util.ObjectUtils;
import infra.util.PropertyMapper;
import infra.util.StringUtils;
import infra.util.function.SingletonSupplier;

import static infra.flyway.config.FlywayAutoConfiguration.FlywayAutoConfigurationRuntimeHints;
import static infra.flyway.config.FlywayAutoConfiguration.FlywayDataSourceCondition;

/**
 * {@link EnableAutoConfiguration Auto-configuration} for Flyway database migrations.
 *
 * @author Dave Syer
 * @author Phillip Webb
 * @author Vedran Pavic
 * @author Stephane Nicoll
 * @author Jacques-Etienne Beaudet
 * @author Eddú Meléndez
 * @author Dominic Gunn
 * @author Dan Zheng
 * @author András Deák
 * @author Semyon Danilov
 * @author Chris Bono
 * @author Moritz Halbritter
 * @author Andy Wilkinson
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
@DisableDIAutoConfiguration(after = DataSourceAutoConfiguration.class)
@ConditionalOnClass(Flyway.class)
@Conditional(FlywayDataSourceCondition.class)
@ConditionalOnBooleanProperty(name = "flyway.enabled", matchIfMissing = true)
@Import(DatabaseInitializationDependencyConfigurer.class)
@ImportRuntimeHints(FlywayAutoConfigurationRuntimeHints.class)
public final class FlywayAutoConfiguration {

  @Component
  @ConfigurationPropertiesBinding
  static StringOrNumberToMigrationVersionConverter stringOrNumberMigrationVersionConverter() {
    return new StringOrNumberToMigrationVersionConverter();
  }

  @Configuration(proxyBeanMethods = false)
  @ConditionalOnClass(JdbcUtils.class)
  @ConditionalOnMissingBean(Flyway.class)
  @EnableConfigurationProperties(FlywayProperties.class)
  static class FlywayConfiguration {

    @Component
    static ResourceProviderCustomizer resourceProviderCustomizer() {
      return new ResourceProviderCustomizer();
    }

    @Component
    @ConditionalOnMissingBean(FlywayConnectionDetails.class)
    static PropertiesFlywayConnectionDetails flywayConnectionDetails(FlywayProperties properties) {
      return new PropertiesFlywayConnectionDetails(properties);
    }

    @Component
    static Flyway flyway(FlywayConnectionDetails connectionDetails, ResourceLoader resourceLoader,
            ObjectProvider<DataSource> dataSource, FlywayProperties properties,
            @FlywayDataSource @Nullable DataSource flywayDataSource,
            ObjectProvider<FlywayConfigurationCustomizer> fluentConfigurationCustomizers,
            List<JavaMigration> javaMigrations, List<Callback> callbacks,
            ResourceProviderCustomizer resourceProviderCustomizer) {
      FluentConfiguration configuration = new FluentConfiguration(resourceLoader.getClassLoader());
      configureDataSource(configuration, flywayDataSource, dataSource.getIfUnique(), connectionDetails);
      configureProperties(configuration, properties);
      configureCallbacks(configuration, callbacks);
      configureJavaMigrations(configuration, javaMigrations);

      for (FlywayConfigurationCustomizer customizer : fluentConfigurationCustomizers) {
        customizer.customize(configuration);
      }

      resourceProviderCustomizer.customize(configuration);
      return configuration.load();
    }

    private static void configureDataSource(FluentConfiguration configuration, @Nullable DataSource flywayDataSource,
            @Nullable DataSource dataSource, FlywayConnectionDetails connectionDetails) {
      DataSource migrationDataSource = getMigrationDataSource(flywayDataSource, dataSource, connectionDetails);
      configuration.dataSource(migrationDataSource);
    }

    private static DataSource getMigrationDataSource(@Nullable DataSource flywayDataSource,
            @Nullable DataSource dataSource, FlywayConnectionDetails connectionDetails) {
      if (flywayDataSource != null) {
        return flywayDataSource;
      }
      String url = connectionDetails.getJdbcUrl();
      if (url != null) {
        DataSourceBuilder<?> builder = DataSourceBuilder.create().type(SimpleDriverDataSource.class);
        builder.url(url);
        applyConnectionDetails(connectionDetails, builder);
        return builder.build();
      }
      String user = connectionDetails.getUsername();
      if (user != null && dataSource != null) {
        DataSourceBuilder<?> builder = DataSourceBuilder.derivedFrom(dataSource)
                .type(SimpleDriverDataSource.class);
        applyConnectionDetails(connectionDetails, builder);
        return builder.build();
      }
      Assert.state(dataSource != null, "Flyway migration DataSource missing");
      return dataSource;
    }

    private static void applyConnectionDetails(FlywayConnectionDetails connectionDetails, DataSourceBuilder<?> builder) {
      builder.username(connectionDetails.getUsername());
      builder.password(connectionDetails.getPassword());
      String driverClassName = connectionDetails.getDriverClassName();
      if (StringUtils.hasText(driverClassName)) {
        builder.driverClassName(driverClassName);
      }
    }

    /**
     * Configure the given {@code configuration} using the given {@code properties}.
     *
     * @param configuration the configuration
     * @param properties the properties
     */
    private static void configureProperties(FluentConfiguration configuration, FlywayProperties properties) {
      PropertyMapper map = PropertyMapper.get();
      String[] locations = new LocationResolver(configuration.getDataSource()).resolveLocations(properties.locations);
      configuration.locations(locations);
      map.from(properties.callbackLocations)
              .when(ObjectUtils::isNotEmpty)
              .to(callbackLocations -> configuration.callbackLocations(
                      new LocationResolver(configuration.getDataSource()).resolveLocations(callbackLocations)));
      map.from(properties.failOnMissingLocations).to(configuration::failOnMissingLocations);
      map.from(properties.encoding).to(configuration::encoding);
      map.from(properties.connectRetries).to(configuration::connectRetries);
      map.from(properties.connectRetriesInterval).asInt(Duration::getSeconds).to(configuration::connectRetriesInterval);
      map.from(properties.lockRetryCount).to(configuration::lockRetryCount);
      map.from(properties.defaultSchema).to(configuration::defaultSchema);
      map.from(properties.schemas).as(StringUtils::toStringArray).to(configuration::schemas);
      map.from(properties.createSchemas).to(configuration::createSchemas);
      map.from(properties.table).to(configuration::table);
      map.from(properties.tablespace).to(configuration::tablespace);
      map.from(properties.baselineDescription).to(configuration::baselineDescription);
      map.from(properties.baselineVersion).to(configuration::baselineVersion);
      map.from(properties.installedBy).to(configuration::installedBy);
      map.from(properties.placeholders).to(configuration::placeholders);
      map.from(properties.placeholderPrefix).to(configuration::placeholderPrefix);
      map.from(properties.placeholderSuffix).to(configuration::placeholderSuffix);
      map.from(properties.placeholderSeparator).to(configuration::placeholderSeparator);
      map.from(properties.placeholderReplacement).to(configuration::placeholderReplacement);
      map.from(properties.sqlMigrationPrefix).to(configuration::sqlMigrationPrefix);
      map.from(properties.sqlMigrationSuffixes).as(StringUtils::toStringArray).to(configuration::sqlMigrationSuffixes);
      map.from(properties.sqlMigrationSeparator).to(configuration::sqlMigrationSeparator);
      map.from(properties.repeatableSqlMigrationPrefix).to(configuration::repeatableSqlMigrationPrefix);
      map.from(properties.target).to(configuration::target);
      map.from(properties.baselineOnMigrate).to(configuration::baselineOnMigrate);
      map.from(properties.cleanDisabled).to(configuration::cleanDisabled);
      map.from(properties.group).to(configuration::group);
      map.from(properties.mixed).to(configuration::mixed);
      map.from(properties.outOfOrder).to(configuration::outOfOrder);
      map.from(properties.skipDefaultCallbacks).to(configuration::skipDefaultCallbacks);
      map.from(properties.skipDefaultResolvers).to(configuration::skipDefaultResolvers);
      map.from(properties.validateMigrationNaming).to(configuration::validateMigrationNaming);
      map.from(properties.validateOnMigrate).to(configuration::validateOnMigrate);
      map.from(properties.initSqls)
              .whenNot(CollectionUtils::isEmpty)
              .as((initSqls) -> StringUtils.collectionToDelimitedString(initSqls, "\n"))
              .to(configuration::initSql);
      map.from(properties.scriptPlaceholderPrefix).to(configuration::scriptPlaceholderPrefix);
      map.from(properties.scriptPlaceholderSuffix).to(configuration::scriptPlaceholderSuffix);
      map.from(properties.powershellExecutable).to(configuration::powershellExecutable);
      map.from(properties.executeInTransaction).to(configuration::executeInTransaction);
      map.from(properties.loggers).to(configuration::loggers);
      map.from(properties.communityDbSupportEnabled).to(configuration::communityDBSupportEnabled);
      map.from(properties.batch).to(configuration::batch);
      map.from(properties.dryRunOutput).to(configuration::dryRunOutput);
      map.from(properties.errorOverrides).to(configuration::errorOverrides);
      map.from(properties.stream).to(configuration::stream);
      map.from(properties.jdbcProperties).whenNot(Map::isEmpty).to(configuration::jdbcProperties);
      map.from(properties.kerberosConfigFile).to(configuration::kerberosConfigFile);
      map.from(properties.outputQueryResults).to(configuration::outputQueryResults);
      map.from(properties.skipExecutingMigrations).to(configuration::skipExecutingMigrations);
      map.from(properties.ignoreMigrationPatterns).as(StringUtils::toStringArray).to(configuration::ignoreMigrationPatterns);
      map.from(properties.detectEncoding).to(configuration::detectEncoding);
    }

    private static void configureCallbacks(FluentConfiguration configuration, List<Callback> callbacks) {
      if (!callbacks.isEmpty()) {
        configuration.callbacks(callbacks.toArray(new Callback[0]));
      }
    }

    private static void configureJavaMigrations(FluentConfiguration flyway, List<JavaMigration> migrations) {
      if (!migrations.isEmpty()) {
        flyway.javaMigrations(migrations.toArray(new JavaMigration[0]));
      }
    }

    @Component
    @ConditionalOnMissingBean
    static FlywayMigrationInitializer flywayInitializer(Flyway flyway, @Nullable FlywayMigrationStrategy migrationStrategy) {
      return new FlywayMigrationInitializer(flyway, migrationStrategy);
    }

    @ConditionalOnClass(name = "org.flywaydb.database.sqlserver.SQLServerConfigurationExtension")
    @Configuration(proxyBeanMethods = false)
    static class SqlServerConfiguration {

      @Component
      static SqlServerFlywayConfigurationCustomizer sqlServerFlywayConfigurationCustomizer(FlywayProperties properties) {
        return new SqlServerFlywayConfigurationCustomizer(properties);
      }

    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "org.flywaydb.database.oracle.OracleConfigurationExtension")
    static class OracleConfiguration {

      @Component
      static OracleFlywayConfigurationCustomizer oracleFlywayConfigurationCustomizer(FlywayProperties properties) {
        return new OracleFlywayConfigurationCustomizer(properties);
      }

    }

    @ConditionalOnClass(name = "org.flywaydb.database.postgresql.PostgreSQLConfigurationExtension")
    @Configuration(proxyBeanMethods = false)
    static class PostgresqlConfiguration {

      @Component
      static PostgresqlFlywayConfigurationCustomizer postgresqlFlywayConfigurationCustomizer(
              FlywayProperties properties) {
        return new PostgresqlFlywayConfigurationCustomizer(properties);
      }

    }

  }

  private static class LocationResolver {

    private static final String VENDOR_PLACEHOLDER = "{vendor}";

    private final DataSource dataSource;

    LocationResolver(DataSource dataSource) {
      this.dataSource = dataSource;
    }

    String[] resolveLocations(List<String> locations) {
      if (usesVendorLocation(locations)) {
        DatabaseDriver databaseDriver = getDatabaseDriver();
        return StringUtils.toStringArray(replaceVendorLocations(locations, databaseDriver));
      }
      return StringUtils.toStringArray(locations);
    }

    private List<String> replaceVendorLocations(List<String> locations, DatabaseDriver databaseDriver) {
      if (databaseDriver == DatabaseDriver.UNKNOWN) {
        return locations;
      }
      String vendor = databaseDriver.getId();
      return locations.stream().map((location) -> location.replace(VENDOR_PLACEHOLDER, vendor)).toList();
    }

    private DatabaseDriver getDatabaseDriver() {
      try {
        String url = JdbcUtils.extractDatabaseMetaData(this.dataSource, DatabaseMetaData::getURL);
        return DatabaseDriver.fromJdbcUrl(url);
      }
      catch (MetaDataAccessException ex) {
        throw new IllegalStateException(ex);
      }

    }

    private boolean usesVendorLocation(Collection<String> locations) {
      for (String location : locations) {
        if (location.contains(VENDOR_PLACEHOLDER)) {
          return true;
        }
      }
      return false;
    }

  }

  /**
   * Convert a String or Number to a {@link MigrationVersion}.
   */
  static class StringOrNumberToMigrationVersionConverter implements GenericConverter {

    private static final Set<ConvertiblePair> CONVERTIBLE_TYPES = Set.of(
            new ConvertiblePair(String.class, MigrationVersion.class),
            new ConvertiblePair(Number.class, MigrationVersion.class));

    @Override
    public Set<ConvertiblePair> getConvertibleTypes() {
      return CONVERTIBLE_TYPES;
    }

    @Override
    public Object convert(@Nullable Object source, TypeDescriptor sourceType, TypeDescriptor targetType) {
      String value = ObjectUtils.nullSafeToString(source);
      return MigrationVersion.fromVersion(value);
    }

  }

  static final class FlywayDataSourceCondition extends AnyNestedCondition {

    FlywayDataSourceCondition() {
      super(ConfigurationPhase.REGISTER_BEAN);
    }

    @ConditionalOnBean(DataSource.class)
    private static final class DataSourceBeanCondition {

    }

    @ConditionalOnBean(JdbcConnectionDetails.class)
    private static final class JdbcConnectionDetailsCondition {

    }

    @ConditionalOnProperty("flyway.url")
    private static final class FlywayUrlCondition {

    }

  }

  static class FlywayAutoConfigurationRuntimeHints implements RuntimeHintsRegistrar {

    @Override
    public void registerHints(RuntimeHints hints, @Nullable ClassLoader classLoader) {
      hints.resources().registerPattern("db/migration/**");
    }

  }

  /**
   * Adapts {@link FlywayProperties} to {@link FlywayConnectionDetails}.
   */
  static final class PropertiesFlywayConnectionDetails implements FlywayConnectionDetails {

    private final FlywayProperties properties;

    PropertiesFlywayConnectionDetails(FlywayProperties properties) {
      this.properties = properties;
    }

    @Override
    public @Nullable String getUsername() {
      return this.properties.user;
    }

    @Override
    public @Nullable String getPassword() {
      return this.properties.password;
    }

    @Override
    public @Nullable String getJdbcUrl() {
      return this.properties.url;
    }

    @Override
    public @Nullable String getDriverClassName() {
      return this.properties.driverClassName;
    }

  }

  @Order(Ordered.HIGHEST_PRECEDENCE)
  static final class OracleFlywayConfigurationCustomizer implements FlywayConfigurationCustomizer {

    private final FlywayProperties properties;

    OracleFlywayConfigurationCustomizer(FlywayProperties properties) {
      this.properties = properties;
    }

    @Override
    public void customize(FluentConfiguration configuration) {
      Extension<OracleConfigurationExtension> extension = new Extension<>(configuration,
              OracleConfigurationExtension.class, "Oracle");
      Oracle properties = this.properties.oracle;
      PropertyMapper map = PropertyMapper.get();
      map.from(properties.sqlplus).to(extension.via(OracleConfigurationExtension::setSqlplus));
      map.from(properties.sqlplusWarn).to(extension.via(OracleConfigurationExtension::setSqlplusWarn));
      map.from(properties.walletLocation).to(extension.via(OracleConfigurationExtension::setWalletLocation));
      map.from(properties.kerberosCacheFile).to(extension.via(OracleConfigurationExtension::setKerberosCacheFile));
    }

  }

  @Order(Ordered.HIGHEST_PRECEDENCE)
  static final class PostgresqlFlywayConfigurationCustomizer implements FlywayConfigurationCustomizer {

    private final FlywayProperties properties;

    PostgresqlFlywayConfigurationCustomizer(FlywayProperties properties) {
      this.properties = properties;
    }

    @Override
    public void customize(FluentConfiguration configuration) {
      Extension<PostgreSQLConfigurationExtension> extension = new Extension<>(configuration,
              PostgreSQLConfigurationExtension.class, "PostgreSQL");
      PropertyMapper map = PropertyMapper.get();
      map.from(properties.postgresql.transactionalLock).to(extension.via(PostgreSQLConfigurationExtension::setTransactionalLock));
    }

  }

  @Order(Ordered.HIGHEST_PRECEDENCE)
  static final class SqlServerFlywayConfigurationCustomizer implements FlywayConfigurationCustomizer {

    private final FlywayProperties properties;

    SqlServerFlywayConfigurationCustomizer(FlywayProperties properties) {
      this.properties = properties;
    }

    @Override
    public void customize(FluentConfiguration configuration) {
      Extension<SQLServerConfigurationExtension> extension = new Extension<>(configuration,
              SQLServerConfigurationExtension.class, "SQL Server");
      PropertyMapper map = PropertyMapper.get();
      map.from(properties.sqlserver.kerberosLoginFile).to(extension.via(this::setKerberosLoginFile));
    }

    private void setKerberosLoginFile(SQLServerConfigurationExtension configuration, String file) {
      configuration.getKerberos().getLogin().setFile(file);
    }

  }

  /**
   * Helper class used to map properties to a {@link ConfigurationExtension}.
   *
   * @param <E> the extension type
   */
  static class Extension<E extends ConfigurationExtension> {

    private final Supplier<E> extension;

    Extension(FluentConfiguration configuration, Class<E> type, String name) {
      this.extension = SingletonSupplier.of(() -> {
        E extension = configuration.getPluginRegister().getExact(type);
        Assert.state(extension != null, () -> "Flyway %s extension missing".formatted(name));
        return extension;
      });
    }

    <T> Consumer<T> via(BiConsumer<E, T> action) {
      return (value) -> action.accept(this.extension.get(), value);
    }

  }

}
