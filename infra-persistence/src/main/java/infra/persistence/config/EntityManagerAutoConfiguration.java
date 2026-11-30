package infra.persistence.config;

import org.jspecify.annotations.Nullable;

import java.time.Clock;
import java.util.List;

import javax.sql.DataSource;

import infra.beans.factory.BeanFactory;
import infra.beans.factory.ObjectProvider;
import infra.context.annotation.config.DisableDIAutoConfiguration;
import infra.context.condition.ConditionalOnBooleanProperty;
import infra.context.condition.ConditionalOnMissingBean;
import infra.context.condition.ConditionalOnSingleCandidate;
import infra.context.properties.EnableConfigurationProperties;
import infra.jdbc.RepositoryManager;
import infra.jdbc.config.RepositoryManagerAutoConfiguration;
import infra.jdbc.format.SqlStatementLogger;
import infra.jdbc.type.TypeHandlerManager;
import infra.persistence.auditing.AuditorAware;
import infra.persistence.DefaultEntityMetadataFactory;
import infra.persistence.EntityManager;
import infra.persistence.EntityMetadataFactory;
import infra.persistence.Pageable;
import infra.persistence.VersionIncrementStrategy;
import infra.persistence.event.DefaultEntityEventRegistry;
import infra.persistence.event.EntityEventRegistry;
import infra.persistence.event.Listener;
import infra.persistence.platform.Platform;
import infra.persistence.query.EntityQueryFactories;
import infra.persistence.query.EntityQueryFactory;
import infra.persistence.query.PropertyConditionStrategy;
import infra.persistence.auditing.AuditingEntityListener;
import infra.persistence.support.DefaultEntityManager;
import infra.persistence.support.IdGeneratorResolver;
import infra.stereotype.Component;
import infra.util.Assert;
import infra.util.UuidGenerator;

/**
 * Auto-configuration class for setting up the {@link EntityManager}.
 * This configuration provides default beans for {@link EntityManager},
 * {@link SqlStatementLogger}, and {@link EntityMetadataFactory} when not already present.
 *
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
@EnableConfigurationProperties(PersistenceProperties.class)
@DisableDIAutoConfiguration(after = RepositoryManagerAutoConfiguration.class)
@ConditionalOnSingleCandidate(DataSource.class)
public final class EntityManagerAutoConfiguration {

  @Component
  @ConditionalOnMissingBean(EntityManager.class)
  public static EntityManager entityManager(RepositoryManager manager, @Nullable Platform platform,
          EntityMetadataFactory entityMetadataFactory, SqlStatementLogger sqlStatementLogger,
          PersistenceProperties properties, @Nullable VersionIncrementStrategy versionIncrementStrategy,
          EntityEventRegistry entityEventRegistry, EntityQueryFactories entityQueryFactories,
          IdGeneratorResolver idGeneratorResolver,
          ObjectProvider<EntityManagerCustomizer> customizers) {
    DefaultEntityManager entityManager = new DefaultEntityManager(manager, platform);

    Assert.isTrue(properties.pageSize > 0, "persistence.page-size must be positive");
    entityManager.setDefaultPageable(Pageable.of(1, properties.pageSize));
    entityManager.setStatementLogger(sqlStatementLogger);
    entityManager.setEntityMetadataFactory(entityMetadataFactory);
    entityManager.setMaxBatchRecords(properties.maxBatchRecords);
    entityManager.setEntityEventRegistry(entityEventRegistry);
    entityManager.setEntityQueryFactories(entityQueryFactories);
    entityManager.setIdGeneratorResolver(idGeneratorResolver);

    if (versionIncrementStrategy != null) {
      entityManager.setVersionIncrementStrategy(versionIncrementStrategy);
    }

    for (EntityManagerCustomizer customizer : customizers) {
      customizer.customize(entityManager);
    }
    return entityManager;
  }

  @Component
  @ConditionalOnMissingBean(IdGeneratorResolver.class)
  static IdGeneratorResolver idGeneratorResolver(BeanFactory beanFactory, @Nullable UuidGenerator uuidGenerator) {
    IdGeneratorResolver resolver = new IdGeneratorResolver(beanFactory);
    resolver.setUuidGenerator(uuidGenerator);
    return resolver;
  }

  @Component
  @ConditionalOnMissingBean(Platform.class)
  public static Platform platform(DataSource dataSource) {
    return Platform.forDataSource(dataSource);
  }

  @Component
  @ConditionalOnMissingBean(EntityQueryFactories.class)
  static EntityQueryFactories entityQueryFactories(EntityMetadataFactory entityMetadataFactory,
          List<EntityQueryFactory> entityQueryFactories, List<PropertyConditionStrategy> strategies) {
    EntityQueryFactories factories = new EntityQueryFactories(entityMetadataFactory, entityQueryFactories);
    for (PropertyConditionStrategy strategy : strategies) {
      factories.addStrategy(strategy);
    }
    return factories;
  }

  @Component
  @ConditionalOnMissingBean(EntityEventRegistry.class)
  static EntityEventRegistry entityEventRegistry(List<Listener> listeners) {
    DefaultEntityEventRegistry registry = new DefaultEntityEventRegistry();
    registry.setListeners(listeners);
    return registry;
  }

  @Component
  @ConditionalOnMissingBean(AuditingEntityListener.class)
  @ConditionalOnBooleanProperty(prefix = "persistence", name = "auditing-enabled")
  static AuditingEntityListener auditingEntityListener(@Nullable Clock clock, @Nullable AuditorAware<?> auditorAware) {
    return new AuditingEntityListener(clock != null ? clock : Clock.systemUTC(),
            auditorAware != null ? auditorAware : () -> null);
  }

  @Component
  @ConditionalOnMissingBean(SqlStatementLogger.class)
  public static SqlStatementLogger sqlStatementLogger() {
    return SqlStatementLogger.sharedInstance;
  }

  @Component
  @ConditionalOnMissingBean(EntityMetadataFactory.class)
  public static EntityMetadataFactory entityMetadataFactory(TypeHandlerManager typeHandlerManager,
          ObjectProvider<EntityMetadataFactoryCustomizer> customizers) {
    DefaultEntityMetadataFactory factory = new DefaultEntityMetadataFactory();
    factory.setTypeHandlerManager(typeHandlerManager);

    for (EntityMetadataFactoryCustomizer customizer : customizers) {
      customizer.customize(factory);
    }
    return factory;
  }
}
