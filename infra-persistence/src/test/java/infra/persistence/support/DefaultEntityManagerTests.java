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

package infra.persistence.support;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import javax.sql.DataSource;

import infra.beans.BeanProperty;
import infra.core.annotation.MergedAnnotation;
import infra.core.annotation.MergedAnnotations;
import infra.dao.IncorrectResultSizeDataAccessException;
import infra.dao.InvalidDataAccessApiUsageException;
import infra.jdbc.AbstractRepositoryManagerTests;
import infra.jdbc.JdbcUpdateAffectedIncorrectNumberOfRowsException;
import infra.jdbc.NamedQuery;
import infra.jdbc.RepositoryManager;
import infra.jdbc.format.SqlStatementLogger;
import infra.jdbc.model.Gender;
import infra.jdbc.model.UserModel;
import infra.jdbc.type.TypeHandler;
import infra.lang.Descriptive;
import infra.persistence.DebugDescriptive;
import infra.persistence.DefaultEntityMetadataFactory;
import infra.persistence.EntityMetadata;
import infra.persistence.EntityMetadataFactory;
import infra.persistence.EntityProperty;
import infra.persistence.EntityPropertyTestFactory;
import infra.persistence.IllegalEntityException;
import infra.persistence.NewEntityIndicator;
import infra.persistence.Order;
import infra.persistence.Page;
import infra.persistence.Pageable;
import infra.persistence.PropertyUpdateStrategy;
import infra.persistence.QueryBuilder;
import infra.persistence.Scroll;
import infra.persistence.ScrollIterator;
import infra.persistence.ScrollPageable;
import infra.persistence.ScrollPosition;
import infra.persistence.ScrollPositionSource;
import infra.persistence.Slice;
import infra.persistence.UpdateStrategySource;
import infra.persistence.annotation.Column;
import infra.persistence.annotation.EntityRef;
import infra.persistence.annotation.Id;
import infra.persistence.annotation.Table;
import infra.persistence.annotation.OrderBy;
import infra.persistence.annotation.OrderByClause;
import infra.persistence.annotation.Transient;
import infra.persistence.annotation.UpdateBy;
import infra.persistence.annotation.Where;
import infra.persistence.event.BatchExecutionListener;
import infra.persistence.event.DeleteEventListener;
import infra.persistence.event.PersistEventListener;
import infra.persistence.event.PostLoadEventListener;
import infra.persistence.event.PostTruncateEventListener;
import infra.persistence.event.UpdateEventListener;
import infra.persistence.model.NoIdModel;
import infra.persistence.platform.GenericPlatform;
import infra.persistence.platform.Platform;
import infra.persistence.query.EntityQueryFactories;
import infra.persistence.query.EntityQueryFactory;
import infra.persistence.query.NoConditionsQuery;
import infra.persistence.query.QueryCondition;
import infra.persistence.query.QueryStatement;
import infra.persistence.sql.OrderSpec;
import infra.persistence.sql.OrderSpecSource;
import infra.persistence.sql.Restrictions;
import infra.test.util.ReflectionTestUtils;
import infra.transaction.TransactionDefinition;
import infra.util.CollectionUtils;
import tools.jackson.databind.json.JsonMapper;

import static infra.persistence.PropertyUpdateStrategy.noneNull;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
class DefaultEntityManagerTests extends AbstractRepositoryManagerTests {

  @Override
  protected void prepareTestsData(DbType dbType, RepositoryManager repositoryManager) {
    repositoryManager.createNamedQuery("drop table if exists t_user").executeUpdate();

    try (NamedQuery query = repositoryManager.createNamedQuery("""
            create table t_user
            (
                id               int auto_increment primary key,
                age              int           default 0    ,
                name             varchar(255)  default null ,
                avatar           varchar(255)  default null ,
                password         varchar(255)  default null ,
                introduce        varchar(1000) default null ,
                email            varchar(255)  default null ,
                gender           int           default -1   ,
                mobile_phone     varchar(36)   default null
            );
            """)) {

      query.executeUpdate();
    }

  }

  @Nested
  class QueryFactoryTests extends AbstractRepositoryManagerTests {

    @Override
    protected void prepareTestsData(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManagerTests.this.prepareTestsData(dbType, repositoryManager);
    }

    @ParameterizedRepositoryManagerTest
    void exception(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);

      assertThatThrownBy(() ->
              entityManager.persist(new Object()))
              .isInstanceOf(IllegalEntityException.class)
              .hasMessageStartingWith("Cannot determine properties");

    }

    @ParameterizedRepositoryManagerTest
    void exposesEntityQueryFactories(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);

      EntityQueryFactories factories = entityManager.getEntityQueryFactories();
      assertThat(factories).isNotNull();

      EntityQueryFactory factory = mock(EntityQueryFactory.class);
      factories.addFactory(factory);

      assertThat(entityManager.getEntityQueryFactories().getFactories()).startsWith(factory);
    }

    @ParameterizedRepositoryManagerTest
    void keepsRegisteredFactoriesWhenMetadataFactoryReplaced(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);

      EntityQueryFactory factory = mock(EntityQueryFactory.class);
      entityManager.getEntityQueryFactories().addFactory(factory);
      entityManager.setEntityMetadataFactory(new DefaultEntityMetadataFactory());

      assertThat(entityManager.getEntityQueryFactories().getFactories()).startsWith(factory);
    }

    @ParameterizedRepositoryManagerTest
    void registeredEntityQueryFactoryTakesEffect(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);

      EntityQueryFactory registered = mock(EntityQueryFactory.class);
      when(registered.createQuery(any())).thenReturn(null);
      when(registered.createCondition(any())).thenReturn(null);
      entityManager.getEntityQueryFactories().addFactory(registered);

      UserModel example = new UserModel();
      example.age = 99;

      // The registered factory must be consulted first for both entry points.
      entityManager.getEntityQueryFactories().createQuery(example);
      entityManager.getEntityQueryFactories().createCondition(example);

      verify(registered).createQuery(example);
      verify(registered).createCondition(example);
    }

  }

  @Nested
  class PersistTests extends AbstractRepositoryManagerTests {

    @Override
    protected void prepareTestsData(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManagerTests.this.prepareTestsData(dbType, repositoryManager);
    }

    @ParameterizedRepositoryManagerTest
    void persist(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);

      UserModel userModel = new UserModel();
      userModel.name = "TODAY";
      userModel.gender = Gender.MALE;
      userModel.age = 10;

      entityManager.persist(userModel);

      assertThat(userModel.id).isNotNull();

      try (NamedQuery query = repositoryManager.createNamedQuery("SELECT * from t_user where id=:id")) {
        query.addParameter("id", userModel.id);
        query.setAutoDerivingColumns(true);

        List<UserModel> userModels = query.fetch(UserModel.class);
        assertThat(userModels).hasSize(1);
        UserModel userModelInDB = CollectionUtils.firstElement(userModels);
        assertThat(userModelInDB).isNotNull();
        assertThat(userModelInDB.age).isEqualTo(userModel.age);
        assertThat(userModelInDB.name).isEqualTo(userModel.name);
        assertThat(userModelInDB.gender).isEqualTo(userModel.gender);
      }
    }

    @ParameterizedRepositoryManagerTest
    void batchPersist(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      entityManager.setMaxBatchRecords(10);

      UserModel userModel = UserModel.male("TODAY", 9);

      List<Object> entities = new ArrayList<>();
      entities.add(userModel);

      for (int i = 0; i < 10; i++) {
        entities.add(UserModel.male("TODAY", 10 + i));
      }

      entityManager.persist(entities);

      try (NamedQuery query = repositoryManager.createNamedQuery("SELECT * from t_user")) {
        query.setAutoDerivingColumns(true);

        List<UserModel> userModels = query.fetch(UserModel.class);
        assertThat(userModels).hasSize(11).isEqualTo(entities);

        UserModel userModelInDB = CollectionUtils.firstElement(userModels);
        assertThat(userModelInDB).isNotNull();
        assertThat(userModelInDB.age).isEqualTo(userModel.age);
        assertThat(userModelInDB.name).isEqualTo(userModel.name);
        assertThat(userModelInDB.gender).isEqualTo(userModel.gender);
      }

    }

    @ParameterizedRepositoryManagerTest
    void batchPersistReturnsAffectedRowCount(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      // force several implicit batch executions plus a final explicit one
      entityManager.setMaxBatchRecords(3);

      List<UserModel> entities = new ArrayList<>();
      for (int i = 0; i < 10; i++) {
        entities.add(UserModel.male("TODAY", 10 + i));
      }

      int rows = entityManager.persist(entities);
      assertThat(rows).isEqualTo(10);

      try (NamedQuery query = repositoryManager.createNamedQuery("SELECT * from t_user")) {
        query.setAutoDerivingColumns(true);
        assertThat(query.fetch(UserModel.class)).hasSize(10);
      }
    }

    @ParameterizedRepositoryManagerTest
    void batchPersistPopulatesKeysAcrossClosedResultSets(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      if (dbType == DbType.HyperSQL) {
        entityManager.setPlatform(new HyperSQLPlatform());
      }
      entityManager.setMaxBatchRecords(10);

      // HyperSQL rejects empty executeBatch calls, so exercise that boundary only on H2.
      int[] sizes = dbType == DbType.H2 ? new int[] { 1_000, 1_007 } : new int[] { 1_007 };
      for (int size : sizes) {
        List<UserModel> entities = new ArrayList<>();
        for (int i = 0; i < size; i++) {
          entities.add(UserModel.male("BATCH-" + size + "-" + i, 10 + i));
        }

        assertThat(entityManager.persist(entities)).isEqualTo(size);
        assertThat(entities).extracting(entity -> entity.id).doesNotContainNull().doesNotHaveDuplicates();
        try (NamedQuery query = repositoryManager.createNamedQuery(
                "SELECT * FROM t_user WHERE name LIKE :prefix ORDER BY id")) {
          query.addParameter("prefix", "BATCH-" + size + "-%");
          query.setAutoDerivingColumns(true);
          assertThat(query.fetch(UserModel.class)).containsExactlyElementsOf(entities);
        }
      }
    }

    @ParameterizedRepositoryManagerTest
    void generatedKeysCanBeClosedRepeatedlyAndStatementReused(DbType dbType, RepositoryManager repositoryManager)
            throws Exception {
      try (Connection connection = DriverManager.getConnection(dbType.url, dbType.user, dbType.pass);
              PreparedStatement statement = connection.prepareStatement(
                      "INSERT INTO t_user (name, age) VALUES (?, ?)", Statement.RETURN_GENERATED_KEYS)) {
        List<Long> ids = new ArrayList<>();
        int batchCount = 1_000;
        int batchSize = 10;
        for (int batch = 0; batch < batchCount; batch++) {
          for (int row = 0; row < batchSize; row++) {
            statement.setString(1, "BATCH-" + batch + "-" + row);
            statement.setInt(2, batch * batchSize + row);
            statement.addBatch();
          }
          assertThat(statement.executeBatch()).hasSize(batchSize);
          ResultSet keys = statement.getGeneratedKeys();
          try (keys) {
            for (int row = 0; row < batchSize; row++) {
              assertThat(keys.next()).isTrue();
              ids.add(keys.getLong(1));
            }
            assertThat(keys.next()).isFalse();
            if (dbType == DbType.H2) {
              assertThat(statement.getGeneratedKeys()).isSameAs(keys);
            }
          }
          assertThat(keys.isClosed()).isTrue();
          keys.close();
          assertThat(statement.isClosed()).isFalse();
        }
        assertThat(ids).hasSize(batchCount * batchSize).doesNotHaveDuplicates();
        try (Statement verification = connection.createStatement();
                ResultSet rows = verification.executeQuery("SELECT id, name, age FROM t_user ORDER BY id")) {
          for (int i = 0; i < ids.size(); i++) {
            assertThat(rows.next()).isTrue();
            assertThat(rows.getLong("id")).isEqualTo(ids.get(i));
            assertThat(rows.getString("name")).isEqualTo("BATCH-" + i / batchSize + "-" + i % batchSize);
            assertThat(rows.getInt("age")).isEqualTo(i);
          }
          assertThat(rows.next()).isFalse();
        }
        // Exercise driver cleanup after explicit result-set closure as well.
        statement.close();
        assertThat(statement.isClosed()).isTrue();
      }
    }

  }

  @Nested
  class EventTests extends AbstractRepositoryManagerTests {

    @Override
    protected void prepareTestsData(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManagerTests.this.prepareTestsData(dbType, repositoryManager);
    }

    @ParameterizedRepositoryManagerTest
    void entityEvents(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);

      List<String> received = new ArrayList<>();
      List<PropertyUpdateStrategy> persistStrategies = new ArrayList<>();
      List<PropertyUpdateStrategy> updateStrategies = new ArrayList<>();
      entityManager.getEntityEventRegistry().addListener(new PersistEventListener<UserModel>() {

        @Override
        public PropertyUpdateStrategy onPrePersist(UserModel entity, EntityMetadata metadata, PropertyUpdateStrategy strategy) {
          persistStrategies.add(strategy);
          // modification performed in a before callback must be picked up
          entity.age = 99;
          received.add("beforePersist");
          return strategy;
        }

        @Override
        public void onPostPersist(UserModel entity, EntityMetadata metadata, List<EntityProperty> properties) {
          assertThat(properties).extracting(EntityProperty::getName).contains("age").doesNotContain("id");
          received.add("afterPersist:" + entity.age);
        }
      });
      entityManager.getEntityEventRegistry().addListener(new UpdateEventListener<UserModel>() {

        @Override
        public PropertyUpdateStrategy onPreUpdate(UserModel entity, EntityMetadata metadata, PropertyUpdateStrategy strategy) {
          updateStrategies.add(strategy);
          received.add("beforeUpdate");
          return strategy;
        }

        @Override
        public void onPostUpdate(UserModel entity, EntityMetadata metadata, List<EntityProperty> properties, int affectedRows) {
          assertThat(properties).extracting(EntityProperty::getName).doesNotContain("id");
          assertThatThrownBy(properties::clear).isInstanceOf(UnsupportedOperationException.class);
          received.add("afterUpdate");
        }
      });

      entityManager.getEntityEventRegistry().addListener(new DeleteEventListener<UserModel>() {

        @Override
        public void onPreDelete(UserModel entity, Object id, EntityMetadata metadata) {
          received.add("beforeDelete");
        }

        @Override
        public void onPostDelete(UserModel entity, Object id, EntityMetadata metadata, int affectedRows) {
          received.add("afterDelete:" + id);
        }
      });

      UserModel user = UserModel.male("TODAY", 10);
      entityManager.persist(user);
      assertThat(user.id).isNotNull();
      assertThat(entityManager.findById(UserModel.class, user.id).age).isEqualTo(99);

      user.age = 20;
      entityManager.updateById(user);

      entityManager.delete(UserModel.class, user.id);

      assertThat(received).containsExactly("beforePersist", "afterPersist:99",
              "beforeUpdate", "afterUpdate", "beforeDelete", "afterDelete:" + user.id);
      assertThat(persistStrategies).hasSize(1);
      assertThat(updateStrategies).hasSize(1);
    }

    @ParameterizedRepositoryManagerTest
    void entityPostLoadEvent(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);

      List<String> received = new ArrayList<>();
      entityManager.getEntityEventRegistry().addListener(new PostLoadEventListener<UserModel>() {

        @Override
        public void onPostLoad(UserModel entity, EntityMetadata metadata) {
          received.add("load:" + entity.name + ",id=" + entity.id);
        }
      });

      UserModel user = UserModel.male("TODAY", 10);
      entityManager.persist(user);

      UserModel loaded = entityManager.findById(UserModel.class, user.id);
      assertThat(loaded.name).isEqualTo("TODAY");
      assertThat(received).containsExactly("load:TODAY,id=" + user.id);
    }

    @ParameterizedRepositoryManagerTest
    void entityPostTruncateEvent(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      if (dbType == DbType.HyperSQL) {
        entityManager.setPlatform(new HyperSQLPlatform());
      }

      List<String> received = new ArrayList<>();
      entityManager.getEntityEventRegistry().addListener(new PostTruncateEventListener() {

        @Override
        public void onPostTruncate(Class<?> entityClass, EntityMetadata metadata) {
          received.add("truncate:" + entityClass.getSimpleName());
        }
      });

      entityManager.persist(UserModel.male("TODAY", 10));
      assertThat(entityManager.count(UserModel.class).intValue()).isEqualTo(1);

      entityManager.truncate(UserModel.class);

      assertThat(entityManager.count(UserModel.class).intValue()).isZero();
      assertThat(received).containsExactly("truncate:UserModel");
    }

  }

  @Nested
  class EntityOperationsTests extends AbstractRepositoryManagerTests {

    @Override
    protected void prepareTestsData(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManagerTests.this.prepareTestsData(dbType, repositoryManager);
    }

    @ParameterizedRepositoryManagerTest
    void findByExample(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);

      UserModel userModel = UserModel.male("TODAY", 9);

      List<Object> entities = new ArrayList<>();
      entities.add(userModel);

      for (int i = 0; i < 10; i++) {
        entities.add(UserModel.male("TODAY", 10 + i));
      }

      entityManager.persist(entities);

      UserForm userForm = new UserForm();
      userForm.name = "TODAY";

      List<UserModel> list = entityManager.find(UserModel.class, userForm);

      assertThat(list).hasSize(entities.size()).isEqualTo(entities);
    }

    @ParameterizedRepositoryManagerTest
    void deleteById(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      createData(entityManager);

      UserModel byId = entityManager.findById(UserModel.class, 1);
      assertThat(byId).isNotNull().extracting("id").isEqualTo(1);

      entityManager.delete(UserModel.class, 1);

      byId = entityManager.findById(UserModel.class, 1);
      assertThat(byId).isNull();
    }

    @ParameterizedRepositoryManagerTest
    void findByIdWithRefEntityWithoutId(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      createData(entityManager);

      UserFailed found = entityManager.findById(UserFailed.class, 1);

      assertThat(found).isNotNull();
      assertThat(found.name).isEqualTo("TODAY");
    }

    @ParameterizedRepositoryManagerTest
    void deleteByEntity(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      createData(entityManager);

      UserModel byId = entityManager.findById(UserModel.class, 1);
      assertThat(byId).isNotNull().extracting("id").isEqualTo(1);

      UserModel userModel = UserModel.forId(1);
      entityManager.delete(userModel);

      byId = entityManager.findById(UserModel.class, 1);
      assertThat(byId).isNull();

      for (int i = 1; i <= 10; i++) {
        byId = entityManager.findById(UserModel.class, i + 1);
        UserModel today = UserModel.male("TODAY", 10 + i - 1);
        today.id = i + 1;
        assertThat(byId).isEqualTo(today);
      }

      //

      userModel = new UserModel();
      userModel.age = 9;
      userModel.name = "TODAY";
      userModel.gender = Gender.MALE;

      int deleteRows = entityManager.delete(userModel);
      assertThat(deleteRows).isZero();

      userModel.age = null;
      userModel.name = "TODAY";
      userModel.gender = Gender.MALE;

      deleteRows = entityManager.delete(userModel);
      assertThat(deleteRows).isEqualTo(10);
    }

    @ParameterizedRepositoryManagerTest
    void deleteByExampleUsesRegisteredEntityQueryFactory(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      createData(entityManager);

      entityManager.getEntityQueryFactories().addFactory(new EntityQueryFactory() {
        @Override
        public QueryStatement createQuery(Object example) {
          return NoConditionsQuery.instance;
        }

        @Override
        public QueryCondition createCondition(Object example) {
          return NoConditionsQuery.instance;
        }
      });

      UserModel example = new UserModel();
      example.name = "NOT_EXISTING";

      // NoConditionsQuery drops the where clause, so every row is deleted.
      int deleteRows = entityManager.delete(example);
      assertThat(deleteRows).isEqualTo(11);
    }

    @ParameterizedRepositoryManagerTest
    void findUnique(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      createData(entityManager);

      assertThatThrownBy(() ->
              entityManager.findUnique(UserModel.class, QueryBuilder.of(Restrictions.or(
                      Restrictions.isNotNull("name"),
                      Restrictions.between("age")), 1, 20)))
              .isInstanceOf(IncorrectResultSizeDataAccessException.class);

      UserModel unique = entityManager.findUnique(UserModel.class,
              QueryBuilder.of(Restrictions.isNotNull("name"))
                      .add(Restrictions.equal("age"), 9));

      assertThat(unique).isNotNull()
              .extracting("id").isEqualTo(1);

      assertThat(unique).extracting("name").isEqualTo("TODAY");
      assertThat(unique).extracting("age").isEqualTo(9);

      int deleteRows = entityManager.delete(unique);
      assertThat(deleteRows).isEqualTo(1);

      // null
      unique = entityManager.findUnique(UserModel.class,
              QueryBuilder.of(Restrictions.isNotNull("name"))
                      .add(Restrictions.equal("age"), 9));
      assertThat(unique).isNull();
    }

    @ParameterizedRepositoryManagerTest
    void updateById(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      createData(entityManager);

      UserModel userModel = entityManager.findById(UserModel.class, 1);
      assertThat(userModel).isNotNull();

      String name = "TEST-UPDATE";
      userModel.setName(name);

      assertThat(entityManager.updateById(userModel, 1)).isEqualTo(1);

      UserModel model = entityManager.findById(UserModel.class, 1);
      assertThat(model).isNotNull();
      assertThat(model.getName()).isEqualTo(name);
      assertThat(userModel.getAge()).isEqualTo(model.getAge());
      assertThat(userModel.getAvatar()).isEqualTo(model.getAvatar());
      assertThat(userModel.getGender()).isEqualTo(model.getGender());

      // throw

      userModel.setId(null);

      assertThatThrownBy(() -> entityManager.updateById(userModel, null, null))
              .isInstanceOf(IllegalArgumentException.class)
              .hasMessage("Entity id is required");

      assertThatThrownBy(() -> entityManager.updateById(userModel))
              .isInstanceOf(InvalidDataAccessApiUsageException.class)
              .hasMessage("Updating an entity, ID value is required");

      assertThatThrownBy(() -> entityManager.updateById(userModel, "errorId"))
              .isInstanceOf(IllegalArgumentException.class)
              .hasMessage("Entity Id matches failed");

      assertThatThrownBy(() -> entityManager.updateById(new NoIdModel(), "errorId"))
              .isInstanceOf(InvalidDataAccessApiUsageException.class)
              .hasMessage("Updating an entity, Id property not found");

      UserModel update = UserModel.forId(1);

      assertThatThrownBy(() -> entityManager.updateById(update, (entity, property) -> false))
              .isInstanceOf(InvalidDataAccessApiUsageException.class)
              .hasMessage("Updating an entity, There is no update properties");

      assertThat(entityManager.updateById(update, (entity, property) -> property.getBeanProperty().getName().equals("age")))
              .isEqualTo(1);

      UserModel newVal = entityManager.findById(UserModel.class, 1);
      assertThat(newVal).isNotNull();
      assertThat(newVal.getAge()).isNull();

    }

    @ParameterizedRepositoryManagerTest
    void findMap(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      createData(entityManager);

      UserModel example = new UserModel();
      example.setName("TODAY");
      assertThat(entityManager.find(UserModel.class, example, "age")).isNotEmpty().hasSize(11);

      assertThat(entityManager.find(UserModel.class,
              QueryBuilder.of(Restrictions.equal("name"), "TODAY"), "age"))
              .isEqualTo(entityManager.find(UserModel.class, example, "age"));
    }

    @ParameterizedRepositoryManagerTest
    void findMapWithMappingFunction(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      createData(entityManager);

      UserModel example = new UserModel();
      example.setName("TODAY");
      assertThat(entityManager.find(UserModel.class, example, UserModel::getAge)).isNotEmpty().hasSize(11);

      assertThat(entityManager.find(UserModel.class, QueryBuilder.of(Restrictions.equal("name"), "TODAY"), UserModel::getAge))
              .isEqualTo(entityManager.find(example, UserModel::getAge));
    }

    @ParameterizedRepositoryManagerTest
    void findList(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      createData(entityManager);

      UserModel example = new UserModel();
      example.setName("TODAY");
      assertThat(entityManager.find(UserModel.class, example)).isNotEmpty().hasSize(11);

      assertThat(entityManager.find(UserModel.class,
              QueryBuilder.of(Restrictions.equal("name"), "TODAY")))
              .isEqualTo(entityManager.find(UserModel.class, example))
              .isEqualTo(entityManager.find(example));
    }

    @ParameterizedRepositoryManagerTest
    void findByExampleMap(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      createData(entityManager);

      UserModel example = new UserModel();
      example.setName("TODAY");
      assertThat(entityManager.find(UserModel.class, example)).isNotEmpty().hasSize(11);

      assertThat(entityManager.find(UserModel.class, Map.of("name", "TODAY")))
              .isEqualTo(entityManager.find(UserModel.class, example))
              .isEqualTo(entityManager.find(example));
    }

    @ParameterizedRepositoryManagerTest
    void findSortBy(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      createData(entityManager);

      assertThat(entityManager.find(UserModel.class, new UserModelOrderByAge()))
              .isEqualTo(entityManager.find(UserModel.class, new UserModelOrderById()));
    }

    @OrderByClause("age DESC")
    @EntityRef(UserModel.class)
    static class UserModelOrderByAge {
    }

    @OrderByClause("id DESC")
    @EntityRef(UserModel.class)
    static class UserModelOrderById {
    }

  }

  @Nested
  class BatchListenerTests extends AbstractRepositoryManagerTests {

    @Override
    protected void prepareTestsData(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManagerTests.this.prepareTestsData(dbType, repositoryManager);
    }

    @ParameterizedRepositoryManagerTest
    void batchPersistListener(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      entityManager.setMaxBatchRecords(120);
      EntityMetadataFactory entityMetadataFactory = ReflectionTestUtils.getField(entityManager, "entityMetadataFactory");
      assertThat(entityMetadataFactory).isNotNull();

      entityManager.getEntityEventRegistry().<BatchExecutionListener>addListener((execution, implicitExecution, e) -> {
        assertThat(implicitExecution).isFalse();
        assertThat(execution.getEntityMetadata()).isEqualTo(entityMetadataFactory.getEntityMetadata(UserModel.class));
        assertThat(execution.getEntities()).hasSize(11);
        assertThat(execution.isAutoGenerateId()).isTrue();
        assertThat(e).isNull();
      });

      createData(entityManager);
    }

  }

  @Nested
  class PagingTests extends AbstractRepositoryManagerTests {

    @Override
    protected void prepareTestsData(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManagerTests.this.prepareTestsData(dbType, repositoryManager);
    }

    @ParameterizedRepositoryManagerTest
    void count(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      if (dbType == DbType.HyperSQL) {
        entityManager.setPlatform(new HyperSQLPlatform());
      }
      UserModel userModel = UserModel.male("TODAY", 9);
      List<Object> entities = new ArrayList<>();
      entities.add(userModel);

      for (int i = 0; i < 100; i++) {
        entities.add(UserModel.male("TODAY", 10 + i));
      }
      entityManager.persist(entities);

      assertThat(entityManager.count(new UserModel())).isEqualTo(101L);
      assertThat(entityManager.count(UserModel.class)).isEqualTo(101L);
      assertThat(entityManager.count(UserModel.class, null)).isEqualTo(101L);
      UserForm userForm = new UserForm();
      userForm.age = 10;
      userForm.name = "TODAY";
      assertThat(entityManager.count(UserModel.class, userForm)).isEqualTo(1L);

    }

    @ParameterizedRepositoryManagerTest
    void page(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      if (dbType == DbType.HyperSQL) {
        entityManager.setPlatform(new HyperSQLPlatform());
      }
      UserModel userModel = UserModel.male("TODAY", 9);

      List<Object> entities = new ArrayList<>();
      entities.add(userModel);

      for (int i = 0; i < 100; i++) {
        entities.add(UserModel.male("TODAY", 10 + i));
      }

      entityManager.persist(entities);

      UserForm userForm = new UserForm();
      userForm.age = 10;
      userForm.name = "TODAY";

      Page<UserModel> page = entityManager.page(UserModel.class, userForm, Pageable.of(1, 10));
      assertThat(page.getRows()).hasSize(1);
      assertThat(page.isFirstPage()).isTrue();
      assertThat(page.isLastPage()).isTrue();
      assertThat(page.hasNextPage()).isFalse();
      assertThat(page.hasPrevPage()).isFalse();
      assertThat(page.getPageNumber()).isEqualTo(1);
      assertThat(page.getLimit()).isEqualTo(10);
      assertThat(page.getNextPage()).isEqualTo(1);
      assertThat(page.getPrevPage()).isEqualTo(1);
      assertThat(page.getTotalPages()).isEqualTo(1);
      assertThat(page.getTotalRows()).isEqualTo(1L);

      //
      page = entityManager.page(UserModel.class, Pageable.of(1, 10));
      assertThat(page.getRows()).hasSize(10);
      assertThat(page.isFirstPage()).isTrue();
      assertThat(page.isLastPage()).isFalse();
      assertThat(page.hasNextPage()).isTrue();
      assertThat(page.hasPrevPage()).isFalse();
      assertThat(page.getPageNumber()).isEqualTo(1);
      assertThat(page.getLimit()).isEqualTo(10);
      assertThat(page.getNextPage()).isEqualTo(2);
      assertThat(page.getPrevPage()).isEqualTo(1);
      assertThat(page.getTotalPages()).isEqualTo(11);
      assertThat(page.getTotalRows()).isEqualTo(101L);
      assertThat(page.getRows().get(0)).isEqualTo(userModel);

      Page<UserModel> beyond = entityManager.page(UserModel.class, Pageable.of(12, 10));
      assertThat(beyond.getRows()).isEmpty();
      assertThat(beyond.getPageNumber()).isEqualTo(12);
      assertThat(beyond.getTotalPages()).isEqualTo(11);
      assertThat(beyond.isLastPage()).isTrue();
      assertThat(beyond.hasNextPage()).isFalse();
      assertThat(beyond.hasPrevPage()).isTrue();

    }

    @ParameterizedRepositoryManagerTest
    void slice(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      if (dbType == DbType.HyperSQL) {
        entityManager.setPlatform(new HyperSQLPlatform());
      }

      Slice<UserModel> empty = entityManager.slice(UserModel.class, Pageable.of(1, 2));
      assertThat(empty.rows()).isEmpty();
      assertThat(empty.hasNext()).isFalse();
      assertThat(empty.hasPrevious()).isFalse();

      entityManager.persist(List.of(
              UserModel.male("same", 10),
              UserModel.male("same", 11),
              UserModel.male("same", 12),
              UserModel.male("same", 13),
              UserModel.male("other", 14)));

      Slice<UserModel> defaultSlice = entityManager.slice(UserModel.class, (Pageable) null);
      assertThat(defaultSlice.pageNumber()).isEqualTo(1);
      assertThat(defaultSlice.pageSize()).isEqualTo(10);
      assertThat(defaultSlice.rows()).hasSize(5);
      assertThat(defaultSlice.hasNext()).isFalse();

      UserForm filter = new UserForm();
      filter.name = "same";
      Slice<UserModel> first = entityManager.slice(UserModel.class, filter, Pageable.of(1, 2));
      assertThat(first.rows()).hasSize(2).allMatch(user -> user.name.equals("same"));
      assertThat(first.pageNumber()).isEqualTo(1);
      assertThat(first.pageSize()).isEqualTo(2);
      assertThat(first.hasNext()).isTrue();
      assertThat(first.hasPrevious()).isFalse();

      Slice<UserModel> second = entityManager.slice(UserModel.class, filter, Pageable.of(2, 2));
      assertThat(second.rows()).hasSize(2).allMatch(user -> user.name.equals("same"));
      assertThat(second.hasNext()).isFalse();
      assertThat(second.hasPrevious()).isTrue();

      Slice<UserModel> beyond = entityManager.slice(UserModel.class, filter, Pageable.of(3, 2));
      assertThat(beyond.rows()).isEmpty();
      assertThat(beyond.hasNext()).isFalse();

      Slice<UserModel> allLast = entityManager.slice(UserModel.class, Pageable.of(3, 2));
      assertThat(allLast.rows()).hasSize(1);
      assertThat(allLast.hasNext()).isFalse();

      QueryCondition condition = entityManager.getEntityQueryFactories().createCondition(Map.of("name", "other"));
      assertThat(entityManager.slice(UserModel.class, condition, Pageable.of(1, 1)).rows())
              .singleElement().extracting(user -> user.name).isEqualTo("other");

      assertThatThrownBy(() -> entityManager.slice(UserModel.class, Pageable.of(0, 2)))
              .isInstanceOf(IllegalArgumentException.class);
      assertThatThrownBy(() -> entityManager.slice(UserModel.class, Pageable.of(1, 0)))
              .isInstanceOf(IllegalArgumentException.class);
      assertThatThrownBy(() -> entityManager.slice(UserModel.class, Pageable.of(1, Integer.MAX_VALUE)))
              .isInstanceOf(IllegalArgumentException.class);
      assertThatThrownBy(() -> entityManager.slice(UserModel.class, Pageable.of(Integer.MAX_VALUE, 2)))
              .isInstanceOf(IllegalArgumentException.class);
      assertThatThrownBy(() -> entityManager.slice(UserModel.class, Pageable.of(1_073_741_825, 4)))
              .isInstanceOf(IllegalArgumentException.class);
      assertThatThrownBy(() -> entityManager.slice(UserModel.class, Pageable.of(Integer.MAX_VALUE, Integer.MAX_VALUE)))
              .isInstanceOf(IllegalArgumentException.class);
    }

  }

  @Nested
  class MutationTests extends AbstractRepositoryManagerTests {

    @Override
    protected void prepareTestsData(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManagerTests.this.prepareTestsData(dbType, repositoryManager);
    }

    @ParameterizedRepositoryManagerTest
    void update(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      createData(entityManager);

      UserModel userModel = entityManager.findById(UserModel.class, 1);
      assertThat(userModel).isNotNull();

      String name = "TEST-UPDATE";
      userModel.setName(name);

      assertThat(entityManager.update(new UserName(1, name))).isEqualTo(1);

      UserModel model = entityManager.findById(UserModel.class, 1);
      assertThat(model).isNotNull();
      assertThat(model.getName()).isEqualTo(name);
      assertThat(userModel.getAge()).isEqualTo(model.getAge());
      assertThat(userModel.getAvatar()).isEqualTo(model.getAvatar());
      assertThat(userModel.getGender()).isEqualTo(model.getGender());

      assertThat(entityManager.update(new UserAge(name, 10))).isEqualTo(1);

      model = entityManager.findUnique(UserModel.class, new UserName(null, name));

      assertThat(model).isNotNull();
      assertThat(model.getName()).isEqualTo(name);
      assertThat(model.getAge()).isEqualTo(10);

      // throw

      assertThatThrownBy(() -> entityManager.update(new UserFailed()))
              .isInstanceOf(InvalidDataAccessApiUsageException.class)
              .hasMessage("Updating an entity, There is no update properties");

      assertThatThrownBy(() -> entityManager.update(new UserFailed(), PropertyUpdateStrategy.always()))
              .isInstanceOf(InvalidDataAccessApiUsageException.class)
              .hasMessage("Updating an entity, There is no update by properties");
    }

    @ParameterizedRepositoryManagerTest
    void truncate(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      if (dbType == DbType.HyperSQL) {
        entityManager.setPlatform(new HyperSQLPlatform());
      }

      createData(entityManager);

      assertThat(entityManager.count(UserModel.class).intValue()).isEqualTo(11);
      assertThat(entityManager.findById(UserModel.class, 1)).isNotNull();

      entityManager.truncate(UserModel.class);

      assertThat(entityManager.count(UserModel.class).intValue()).isEqualTo(0);
      assertThat(entityManager.findById(UserModel.class, 1)).isNull();
    }

    @ParameterizedRepositoryManagerTest
    void saveOrUpdate(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);

      UserModel model = UserModel.male("TODAY", 2);
      entityManager.saveOrUpdate(model);

      List<UserModel> userModels = entityManager.find(model);
      assertThat(userModels).contains(model).hasSize(1);
    }

    @ParameterizedRepositoryManagerTest
    void persistWithStrategy(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      UserModel entity = UserModel.male("TEST-STRATEGY", 20);
      int rows = entityManager.persist(entity, PropertyUpdateStrategy.noneNull());
      assertThat(rows).isEqualTo(1);
    }

    @ParameterizedRepositoryManagerTest
    void persistWithAssignedId(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      AssignedUser entity = new AssignedUser();
      entity.id = 999;
      entity.name = "ASSIGNED-ID";
      int rows = entityManager.persist(entity);
      assertThat(rows).isEqualTo(1);
      assertThat(entity.id).isEqualTo(999);
      assertThat(entityManager.findById(UserModel.class, 999)).isNotNull();
    }

    @ParameterizedRepositoryManagerTest
    void persistIterable(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      if (dbType == DbType.HyperSQL) {
        entityManager.setPlatform(new HyperSQLPlatform());
      }
      List<UserModel> entities = List.of(
              UserModel.male("BATCH-1", 10),
              UserModel.male("BATCH-2", 11));
      entityManager.persist(entities);
      assertThat(entityManager.count(UserModel.class).intValue()).isEqualTo(2);
    }

    @ParameterizedRepositoryManagerTest
    void persistIterableWithStrategy(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      List<UserModel> entities = List.of(UserModel.male("BATCH-S", 10));
      entityManager.persist(entities, PropertyUpdateStrategy.noneNull());
      List<UserModel> found = entityManager.find(UserModel.class);
      assertThat(found).hasSize(1);
    }

    @ParameterizedRepositoryManagerTest
    void updateWithStrategy(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      createData(entityManager);

      UserModel user = entityManager.findById(UserModel.class, 1);
      user.setName("UPDATED-STRATEGY");
      int rows = entityManager.update(user, PropertyUpdateStrategy.noneNull());
      assertThat(rows).isEqualTo(1);
      assertThat(entityManager.findById(UserModel.class, 1).getName()).isEqualTo("UPDATED-STRATEGY");
    }

    @ParameterizedRepositoryManagerTest
    void updateByIdWithExplicitId(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      createData(entityManager);

      UserName userName = new UserName(1, "EXPLICIT-ID");
      int rows = entityManager.updateById(userName, 1);
      assertThat(rows).isEqualTo(1);
      assertThat(entityManager.findById(UserModel.class, 1).getName()).isEqualTo("EXPLICIT-ID");
    }

    @ParameterizedRepositoryManagerTest
    void updateByIdWithStrategy(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      createData(entityManager);

      UserName userName = new UserName(1, "STRATEGY-UPDATE");
      int rows = entityManager.updateById(userName, PropertyUpdateStrategy.always());
      assertThat(rows).isEqualTo(1);
    }

    @ParameterizedRepositoryManagerTest
    void saveOrUpdateWithStrategy(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      UserModel model = UserModel.male("SAVE-UPDATE", 25);
      int rows = entityManager.saveOrUpdate(model, PropertyUpdateStrategy.noneNull());
      assertThat(rows).isEqualTo(1);
      assertThat(entityManager.find(model)).hasSize(1);
    }

    @ParameterizedRepositoryManagerTest
    void findByExampleMapWithKey(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      createData(entityManager);

      UserModel example = new UserModel();
      example.setName("TODAY");
      Map<Integer, UserModel> map = entityManager.find(UserModel.class, example, "id");
      assertThat(map).isNotEmpty();
    }

    @ParameterizedRepositoryManagerTest
    void findByKeyMapper(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      createData(entityManager);

      Map<String, UserModel> map = entityManager.find(UserModel.class, (Function<UserModel, String>) u -> u.getName());
      assertThat(map).isNotEmpty();
    }

  }

  @Nested
  class QueryResultsTests extends AbstractRepositoryManagerTests {

    @Override
    protected void prepareTestsData(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManagerTests.this.prepareTestsData(dbType, repositoryManager);
    }

    @ParameterizedRepositoryManagerTest
    void countByExample(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      if (dbType == DbType.HyperSQL) {
        entityManager.setPlatform(new HyperSQLPlatform());
      }
      createData(entityManager);

      UserModel example = UserModel.forId(1);
      Number count = entityManager.count(example);
      assertThat(count.intValue()).isEqualTo(1);
    }

    @ParameterizedRepositoryManagerTest
    void countByEntityClassAndExample(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      if (dbType == DbType.HyperSQL) {
        entityManager.setPlatform(new HyperSQLPlatform());
      }
      createData(entityManager);

      Number count = entityManager.count(UserModel.class, UserModel.forId(1));
      assertThat(count.intValue()).isEqualTo(1);
    }

    @ParameterizedRepositoryManagerTest
    void pageAll(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      if (dbType == DbType.HyperSQL) {
        entityManager.setPlatform(new HyperSQLPlatform());
      }
      createData(entityManager);

      Page<UserModel> page = entityManager.page(UserModel.class, (QueryCondition) null);
      assertThat(page.getRows()).isNotEmpty();
    }

    @ParameterizedRepositoryManagerTest
    void pageByExampleWithPageable(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      if (dbType == DbType.HyperSQL) {
        entityManager.setPlatform(new HyperSQLPlatform());
      }
      UserModel model = UserModel.male("PAGE-TEST", 9);
      entityManager.persist(model);
      entityManager.persist(UserModel.male("PAGE-TEST", 10));

      UserModel example = new UserModel();
      example.setName("PAGE-TEST");
      Page<UserModel> page = entityManager.page(example, Pageable.of(1, 1));
      assertThat(page.getRows()).hasSize(1);
      assertThat(page.getTotalRows().intValue()).isGreaterThanOrEqualTo(2);
    }

  }

  @Nested
  class ConfigurationTests {

    @Test
    void shouldCreateEntityManagerWithRepositoryManager() {
      RepositoryManager repositoryManager = mock(RepositoryManager.class);
      DataSource dataSource = mock(DataSource.class);
      when(repositoryManager.getDataSource()).thenReturn(dataSource);

      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);

      assertThat(entityManager).isNotNull();
    }

    @Test
    void shouldSetPlatform() {
      RepositoryManager repositoryManager = mock(RepositoryManager.class);
      DataSource dataSource = mock(DataSource.class);
      when(repositoryManager.getDataSource()).thenReturn(dataSource);

      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);

      Platform customPlatform = mock(Platform.class);
      entityManager.setPlatform(customPlatform);

      // Should accept non-null platform
      assertThatCode(() -> entityManager.setPlatform(customPlatform)).doesNotThrowAnyException();

      // Should handle null platform by using default
      assertThatCode(() -> entityManager.setPlatform(null)).doesNotThrowAnyException();
    }

    @Test
    void shouldSetDefaultUpdateStrategy() {
      RepositoryManager repositoryManager = mock(RepositoryManager.class);
      DataSource dataSource = mock(DataSource.class);
      when(repositoryManager.getDataSource()).thenReturn(dataSource);

      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);

      PropertyUpdateStrategy strategy = PropertyUpdateStrategy.always();
      entityManager.setDefaultUpdateStrategy(strategy);

      // Should accept non-null strategy
      assertThatCode(() -> entityManager.setDefaultUpdateStrategy(strategy)).doesNotThrowAnyException();

      // Should reject null strategy
      assertThatThrownBy(() -> entityManager.setDefaultUpdateStrategy(null))
              .isInstanceOf(IllegalArgumentException.class)
              .hasMessage("defaultUpdateStrategy is required");
    }

    @Test
    void shouldSetDefaultPageable() {
      RepositoryManager repositoryManager = mock(RepositoryManager.class);
      DataSource dataSource = mock(DataSource.class);
      when(repositoryManager.getDataSource()).thenReturn(dataSource);

      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);

      Pageable pageable = Pageable.of(1, 10);
      entityManager.setDefaultPageable(pageable);

      // Should accept non-null pageable
      assertThatCode(() -> entityManager.setDefaultPageable(pageable)).doesNotThrowAnyException();

      // Should reject null pageable
      assertThatThrownBy(() -> entityManager.setDefaultPageable(null))
              .isInstanceOf(IllegalArgumentException.class)
              .hasMessage("defaultPageable is required");
    }

    @Test
    void shouldSetEntityMetadataFactory() {
      RepositoryManager repositoryManager = mock(RepositoryManager.class);
      DataSource dataSource = mock(DataSource.class);
      when(repositoryManager.getDataSource()).thenReturn(dataSource);

      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);

      EntityMetadataFactory factory = mock(EntityMetadataFactory.class);
      entityManager.setEntityMetadataFactory(factory);

      // Should accept non-null factory
      assertThatCode(() -> entityManager.setEntityMetadataFactory(factory)).doesNotThrowAnyException();

      // Should reject null factory
      assertThatThrownBy(() -> entityManager.setEntityMetadataFactory(null))
              .isInstanceOf(IllegalArgumentException.class)
              .hasMessage("EntityMetadataFactory is required");
    }

    @Test
    void shouldSetMaxBatchRecords() {
      RepositoryManager repositoryManager = mock(RepositoryManager.class);
      DataSource dataSource = mock(DataSource.class);
      when(repositoryManager.getDataSource()).thenReturn(dataSource);

      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);

      // Should accept non-negative values
      assertThatCode(() -> entityManager.setMaxBatchRecords(0)).doesNotThrowAnyException();
      assertThatCode(() -> entityManager.setMaxBatchRecords(100)).doesNotThrowAnyException();

      // Should reject negative values
      assertThatThrownBy(() -> entityManager.setMaxBatchRecords(-1))
              .isInstanceOf(IllegalArgumentException.class)
              .hasMessage("maxBatchRecords should be a non-negative value");
    }

    @Test
    void shouldGetMaxBatchRecords() {
      RepositoryManager repositoryManager = mock(RepositoryManager.class);
      DataSource dataSource = mock(DataSource.class);
      when(repositoryManager.getDataSource()).thenReturn(dataSource);

      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);

      entityManager.setMaxBatchRecords(50);
      assertThat(entityManager.getMaxBatchRecords()).isEqualTo(50);

      entityManager.setMaxBatchRecords(0);
      assertThat(entityManager.getMaxBatchRecords()).isEqualTo(0);
    }

    @Test
    void shouldAddBatchPersistListeners() {
      RepositoryManager repositoryManager = mock(RepositoryManager.class);
      DataSource dataSource = mock(DataSource.class);
      when(repositoryManager.getDataSource()).thenReturn(dataSource);

      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);

      BatchExecutionListener listener1 = mock(BatchExecutionListener.class);
      BatchExecutionListener listener2 = mock(BatchExecutionListener.class);

      // Should accept varargs listeners
      assertThatCode(() -> entityManager.getEntityEventRegistry().addListeners(List.of(listener1, listener2))).doesNotThrowAnyException();

      // Should accept single listener
      assertThatCode(() -> entityManager.getEntityEventRegistry().addListener(listener1)).doesNotThrowAnyException();
      assertThatCode(() -> entityManager.getEntityEventRegistry().addListeners(List.of(listener1))).doesNotThrowAnyException();
    }

    @Test
    void shouldSetBatchPersistListeners() {
      RepositoryManager repositoryManager = mock(RepositoryManager.class);
      DataSource dataSource = mock(DataSource.class);
      when(repositoryManager.getDataSource()).thenReturn(dataSource);

      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);

      List<BatchExecutionListener> listeners = new ArrayList<>();
      listeners.add(mock(BatchExecutionListener.class));
      listeners.add(mock(BatchExecutionListener.class));

      // Should accept non-null collection
      assertThatCode(() -> entityManager.getEntityEventRegistry().addListeners(listeners)).doesNotThrowAnyException();
      assertThatCode(() -> entityManager.getEntityEventRegistry().addListeners(listeners)).doesNotThrowAnyException();

      // Should accept null (clears listeners)
      assertThatCode(() -> entityManager.getEntityEventRegistry().setListeners(null)).doesNotThrowAnyException();
    }

    @Test
    void shouldSetStatementLogger() {
      RepositoryManager repositoryManager = mock(RepositoryManager.class);
      DataSource dataSource = mock(DataSource.class);
      when(repositoryManager.getDataSource()).thenReturn(dataSource);

      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);

      SqlStatementLogger logger = mock(SqlStatementLogger.class);
      entityManager.setStatementLogger(logger);

      // Should accept non-null logger
      assertThatCode(() -> entityManager.setStatementLogger(logger)).doesNotThrowAnyException();

      // Should reject null logger
      assertThatThrownBy(() -> entityManager.setStatementLogger(null))
              .isInstanceOf(IllegalArgumentException.class)
              .hasMessage("SqlStatementLogger is required");
    }

    @Test
    void shouldSetTransactionConfig() {
      RepositoryManager repositoryManager = mock(RepositoryManager.class);
      DataSource dataSource = mock(DataSource.class);
      when(repositoryManager.getDataSource()).thenReturn(dataSource);

      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);

      TransactionDefinition definition = mock(TransactionDefinition.class);

      // Should accept non-null definition
      assertThatCode(() -> entityManager.setTransactionConfig(definition)).doesNotThrowAnyException();

      // Should accept null (defaults)
      assertThatCode(() -> entityManager.setTransactionConfig(null)).doesNotThrowAnyException();
    }

    @Test
    void shouldHandleDefaultPageable() {
      RepositoryManager repositoryManager = mock(RepositoryManager.class);
      DataSource dataSource = mock(DataSource.class);
      when(repositoryManager.getDataSource()).thenReturn(dataSource);

      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);

      Pageable defaultPageable = entityManager.defaultPageable();
      assertThat(defaultPageable).isNotNull();
    }

    @Test
    void shouldHandleDefaultUpdateStrategy() {
      RepositoryManager repositoryManager = mock(RepositoryManager.class);
      DataSource dataSource = mock(DataSource.class);
      when(repositoryManager.getDataSource()).thenReturn(dataSource);

      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);

      Object entity = new Object();
      PropertyUpdateStrategy strategy = entityManager.defaultUpdateStrategy(entity);
      assertThat(strategy).isNotNull();

      // Test with UpdateStrategySource
      UpdateStrategySource source = PropertyUpdateStrategy::always;
      PropertyUpdateStrategy sourceStrategy = entityManager.defaultUpdateStrategy(source);
      assertThat(sourceStrategy).isEqualTo(PropertyUpdateStrategy.always());
    }

  }

  @Table("t_user")
  static class AssignedUser {
    @Id
    public Integer id;
    public String name;
  }

  @Nested
  class SqlSupportTests {

    @Test
    void shouldAssertUpdateCountSuccessfully() {
      String sql = "UPDATE test SET col = ?";

      // Should not throw exception when actual count matches expected count
      assertThatCode(() -> DefaultEntityManager.assertUpdateCount(sql, 5, 5)).doesNotThrowAnyException();
    }

    @Test
    void shouldAssertUpdateCountFailure() {
      String sql = "UPDATE test SET col = ?";

      // Should throw exception when actual count doesn't match expected count
      assertThatThrownBy(() -> DefaultEntityManager.assertUpdateCount(sql, 3, 5))
              .isInstanceOf(JdbcUpdateAffectedIncorrectNumberOfRowsException.class);
    }

    @Test
    void shouldPrepareStatementWithAutoGenerateId() throws SQLException {
      Connection connection = mock(Connection.class);
      String sql = "INSERT INTO test VALUES (?)";
      PreparedStatement statement = mock(PreparedStatement.class);

      when(connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)).thenReturn(statement);

      RepositoryManager repositoryManager = mock(RepositoryManager.class);
      DataSource dataSource = mock(DataSource.class);
      when(repositoryManager.getDataSource()).thenReturn(dataSource);

      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);

      PreparedStatement result = entityManager.prepareStatement(connection, sql, true);
      assertThat(result).isEqualTo(statement);
      verify(connection).prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
    }

    @Test
    void shouldPrepareStatementWithoutAutoGenerateId() throws SQLException {
      Connection connection = mock(Connection.class);
      String sql = "INSERT INTO test VALUES (?)";
      PreparedStatement statement = mock(PreparedStatement.class);

      when(connection.prepareStatement(sql)).thenReturn(statement);

      RepositoryManager repositoryManager = mock(RepositoryManager.class);
      DataSource dataSource = mock(DataSource.class);
      when(repositoryManager.getDataSource()).thenReturn(dataSource);

      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);

      PreparedStatement result = entityManager.prepareStatement(connection, sql, false);
      assertThat(result).isEqualTo(statement);
      verify(connection).prepareStatement(sql);
    }

  }

  @Nested
  class EntityPropertyTests {

    @Test
    void shouldHandleEntityPropertySetValue() throws SQLException {
      // Create a simple test entity
      class TestEntity {
        String name;
      }

      TestEntity entity = new TestEntity();
      entity.name = "test";

      // Mock BeanProperty
      BeanProperty beanProperty = mock(BeanProperty.class);
      when(beanProperty.getValue(entity)).thenReturn("testValue");

      // Mock TypeHandler
      TypeHandler<Object> typeHandler = mock(TypeHandler.class);

      // Create EntityProperty
      EntityProperty entityProperty = EntityPropertyTestFactory.create(beanProperty, "test_column", typeHandler, false);

      // Mock PreparedStatement
      PreparedStatement ps = mock(PreparedStatement.class);

      // Test setTo method
      assertThatCode(() -> entityProperty.setTo(ps, 1, entity)).doesNotThrowAnyException();
      verify(beanProperty).getValue(entity);
      verify(typeHandler).setParameter(ps, 1, "testValue");

      // Test setParameter method
      assertThatCode(() -> entityProperty.setParameter(ps, 2, "directValue")).doesNotThrowAnyException();
      verify(typeHandler).setParameter(ps, 2, "directValue");
    }

    @Test
    void shouldHandleEntityPropertyGetValue() {
      // Create a simple test entity
      class TestEntity {
        String name = "testName";
      }

      TestEntity entity = new TestEntity();

      // Mock BeanProperty
      BeanProperty beanProperty = mock(BeanProperty.class);
      when(beanProperty.getValue(entity)).thenReturn("testName");

      // Mock TypeHandler
      @SuppressWarnings("unchecked")
      TypeHandler<Object> typeHandler = mock(TypeHandler.class);

      // Create EntityProperty
      EntityProperty entityProperty = EntityPropertyTestFactory.create(beanProperty, "test_column", typeHandler, false);

      // Test getValue method
      Object value = entityProperty.getValue(entity);
      assertThat(value).isEqualTo("testName");
      verify(beanProperty).getValue(entity);
    }

    @Test
    void shouldHandleEntityPropertySetValueToEntity() throws SQLException {
      // Create a simple test entity
      class TestEntity {
        String name;
      }

      TestEntity entity = new TestEntity();

      // Mock BeanProperty
      BeanProperty beanProperty = mock(BeanProperty.class);

      // Mock TypeHandler
      @SuppressWarnings("unchecked")
      TypeHandler<Object> typeHandler = mock(TypeHandler.class);
      when(typeHandler.getResult(any(ResultSet.class), anyInt())).thenReturn("resultValue");

      // Create EntityProperty
      EntityProperty entityProperty = EntityPropertyTestFactory.create(beanProperty, "test_column", typeHandler, false);

      // Mock ResultSet
      ResultSet rs = mock(ResultSet.class);

      // Test setProperty method
      assertThatCode(() -> entityProperty.setProperty(entity, rs, 1)).doesNotThrowAnyException();
      verify(typeHandler).getResult(rs, 1);
      verify(beanProperty).setDirectly(entity, "resultValue");
    }

    @Test
    void shouldHandleEntityPropertyAnnotations() {
      // Mock BeanProperty
      BeanProperty beanProperty = mock(BeanProperty.class);
      MergedAnnotations mergedAnnotations = mock(MergedAnnotations.class);
      when(beanProperty.mergedAnnotations()).thenReturn(mergedAnnotations);

      // Mock TypeHandler
      @SuppressWarnings("unchecked")
      TypeHandler<Object> typeHandler = mock(TypeHandler.class);

      // Create EntityProperty
      EntityProperty entityProperty = EntityPropertyTestFactory.create(beanProperty, "test_column", typeHandler, false);

      // Test getAnnotations method
      MergedAnnotations result = entityProperty.getAnnotations();
      assertThat(result).isEqualTo(mergedAnnotations);

      // Test getAnnotation method
      Class<Id> annotationType = Id.class;
      MergedAnnotation<Id> mergedAnnotation = mock(MergedAnnotation.class);
      when(mergedAnnotations.get(annotationType)).thenReturn(mergedAnnotation);

      MergedAnnotation<Id> annotationResult = entityProperty.getAnnotation(annotationType);
      assertThat(annotationResult).isEqualTo(mergedAnnotation);

      // Test isPresent method
      when(mergedAnnotations.isPresent(annotationType)).thenReturn(true);
      boolean present = entityProperty.isPresent(annotationType);
      assertThat(present).isTrue();
    }

    @Test
    void shouldHandleEntityPropertyWithIdProperty() {
      // Mock BeanProperty
      BeanProperty beanProperty = mock(BeanProperty.class);
      when(beanProperty.getName()).thenReturn("id");

      // Mock TypeHandler
      @SuppressWarnings("unchecked")
      TypeHandler<Object> typeHandler = mock(TypeHandler.class);

      // Create EntityProperty with isIdProperty = true
      EntityProperty entityProperty = EntityPropertyTestFactory.create(beanProperty, "id_column", typeHandler, true);

      assertThat(entityProperty.isIdProperty()).isTrue();
      assertThat(entityProperty.getColumnName().getText()).isEqualTo("id_column");
      assertThat(entityProperty.getBeanProperty()).isEqualTo(beanProperty);
    }

    @Test
    void shouldHandleEntityPropertyWithoutIdProperty() {
      // Mock BeanProperty
      BeanProperty beanProperty = mock(BeanProperty.class);
      when(beanProperty.getName()).thenReturn("name");

      // Mock TypeHandler
      @SuppressWarnings("unchecked")
      TypeHandler<Object> typeHandler = mock(TypeHandler.class);

      // Create EntityProperty with isIdProperty = false
      EntityProperty entityProperty = EntityPropertyTestFactory.create(beanProperty, "name_column", typeHandler, false);

      assertThat(entityProperty.isIdProperty()).isFalse();
      assertThat(entityProperty.getColumnName().getText()).isEqualTo("name_column");
      assertThat(entityProperty.getBeanProperty()).isEqualTo(beanProperty);
    }

  }

  @Nested
  class EntityHelpersTests {

    @Test
    void shouldHandleIsNewWithNewEntityIndicator() {
      RepositoryManager repositoryManager = mock(RepositoryManager.class);
      DataSource dataSource = mock(DataSource.class);
      when(repositoryManager.getDataSource()).thenReturn(dataSource);

      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);

      // Mock NewEntityIndicator
      NewEntityIndicator entity = mock(NewEntityIndicator.class);
      when(entity.isNew()).thenReturn(true);

      assertThat(entityManager.isNew(entity)).isTrue();

      when(entity.isNew()).thenReturn(false);
      assertThat(entityManager.isNew(entity)).isFalse();
    }

    @Test
    void shouldSetParametersCorrectly() throws SQLException {
      Object entity = new Object();

      // Mock EntityProperties
      EntityProperty prop1 = mock(EntityProperty.class);
      EntityProperty prop2 = mock(EntityProperty.class);

      ArrayList<EntityProperty> properties = new ArrayList<>();
      properties.add(prop1);
      properties.add(prop2);

      PreparedStatement statement = mock(PreparedStatement.class);

      DefaultEntityManager.setParameters(entity, properties, statement);

      verify(prop1).setTo(statement, 1, entity);
      verify(prop2).setTo(statement, 2, entity);
    }

  }

  @Nested
  class LoggingTests {

    @Test
    void shouldGetDescriptionFromDescriptiveObject() {
      Descriptive descriptive = mock(Descriptive.class);
      when(descriptive.getDescription()).thenReturn("Test description");

      RepositoryManager repositoryManager = mock(RepositoryManager.class);
      DataSource dataSource = mock(DataSource.class);
      when(repositoryManager.getDataSource()).thenReturn(dataSource);

      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);

      String description = entityManager.getDescription(descriptive);

      assertThat(description).isEqualTo("Test description");
    }

    @Test
    void shouldGetDescriptionFromNonDescriptiveObject() {
      Object nonDescriptive = new Object();

      RepositoryManager repositoryManager = mock(RepositoryManager.class);
      DataSource dataSource = mock(DataSource.class);
      when(repositoryManager.getDataSource()).thenReturn(dataSource);

      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);

      String description = entityManager.getDescription(nonDescriptive);

      assertThat(description).isEqualTo("Query entities without conditions");
    }

    @Test
    void shouldGetDebugLogMessageFromDebugDescriptive() {
      DebugDescriptive debugDescriptive = mock(DebugDescriptive.class);
      Object logMessage = new Object();
      when(debugDescriptive.getDebugLogMessage()).thenReturn(logMessage);

      RepositoryManager repositoryManager = mock(RepositoryManager.class);
      DataSource dataSource = mock(DataSource.class);
      when(repositoryManager.getDataSource()).thenReturn(dataSource);

      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);

      Object result = entityManager.getDebugLogMessage(debugDescriptive);

      assertThat(result).isEqualTo(logMessage);
    }

    @Test
    void shouldGetDebugLogMessageFromDescriptive() {
      Descriptive descriptive = mock(Descriptive.class);
      when(descriptive.getDescription()).thenReturn("Test description");

      RepositoryManager repositoryManager = mock(RepositoryManager.class);
      DataSource dataSource = mock(DataSource.class);
      when(repositoryManager.getDataSource()).thenReturn(dataSource);

      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);

      Object result = entityManager.getDebugLogMessage(descriptive);

      assertThat(result.toString()).contains("Test description");
    }

    @Test
    void shouldGetDebugLogMessageFromNonDescriptive() {
      Object nonDescriptive = new Object();

      RepositoryManager repositoryManager = mock(RepositoryManager.class);
      DataSource dataSource = mock(DataSource.class);
      when(repositoryManager.getDataSource()).thenReturn(dataSource);

      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);

      Object result = entityManager.getDebugLogMessage(nonDescriptive);

      assertThat(result.toString()).contains("Query entities without conditions");
    }

  }

  @Nested
  class IterateTests extends AbstractRepositoryManagerTests {

    @Override
    protected void prepareTestsData(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManagerTests.this.prepareTestsData(dbType, repositoryManager);
    }

    @ParameterizedRepositoryManagerTest
    void iterateAll(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      createData(entityManager);

      try (var iterator = entityManager.iterate(UserModel.class)) {
        assertThat(iterator.getCurrentIndex()).isEqualTo(-1);
        assertThat(iterator.hasNext()).isTrue();
        assertThat(iterator.hasNext()).isTrue();
        assertThat(iterator.next().age).isEqualTo(9);
        assertThat(iterator.getCurrentIndex()).isZero();

        int count = 1;
        while (iterator.hasNext()) {
          iterator.next();
          count++;
        }
        assertThat(count).isEqualTo(11);
        assertThat(iterator.getCurrentIndex()).isEqualTo(10);
        assertThat(iterator.hasNext()).isFalse();
        assertThatThrownBy(iterator::next).isInstanceOf(java.util.NoSuchElementException.class);
      }
    }

    @ParameterizedRepositoryManagerTest
    void iterateByExample(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      createData(entityManager);

      UserModel example = UserModel.forId(1);
      try (var iterator = entityManager.iterate(example)) {
        assertThat(iterator.list()).singleElement().extracting(user -> user.id).isEqualTo(1);
      }
      try (var iterator = entityManager.iterate(UserModel.class, example)) {
        assertThat(iterator.first()).extracting(user -> user.id).isEqualTo(1);
      }
      try (var iterator = entityManager.iterate(UserModel.class, Map.of("age", 999))) {
        assertThat(iterator.list()).isEmpty();
      }
    }

    @ParameterizedRepositoryManagerTest
    void iterateByStatement(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      createData(entityManager);

      QueryStatement statement = QueryBuilder.of(Restrictions.between("age"), 10, 12);
      try (var iterator = entityManager.iterate(UserModel.class, statement)) {
        assertThat(iterator.list()).extracting(user -> user.age).containsExactlyInAnyOrder(10, 11, 12);
      }
      try (var iterator = entityManager.iterate(UserModel.class, (QueryStatement) null)) {
        assertThat(iterator.list()).hasSize(11);
      }
    }

    @ParameterizedRepositoryManagerTest
    void iterateWithConsumers(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      createData(entityManager);

      List<Integer> ids = new ArrayList<>();
      entityManager.iterate(UserModel.forId(1), user -> ids.add(user.id));
      assertThat(ids).containsExactly(1);

      ids.clear();
      entityManager.iterate(UserModel.class, Map.of("age", 10), user -> ids.add(user.id));
      assertThat(ids).containsExactly(2);

      ids.clear();
      entityManager.iterate(UserModel.class, QueryBuilder.of(Restrictions.between("age"), 10, 12), user -> ids.add(user.id));
      assertThat(ids).containsExactlyInAnyOrder(2, 3, 4);

      ids.clear();
      entityManager.iterate(UserModel.class, Map.of("age", 999), user -> ids.add(user.id));
      assertThat(ids).isEmpty();
    }

    @ParameterizedRepositoryManagerTest
    void iterateResults(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      createData(entityManager);

      try (var iterator = entityManager.iterate(UserModel.class)) {
        assertThat(iterator.toMap("id")).hasSize(11).containsKey(1);
      }
      try (var iterator = entityManager.iterate(UserModel.class)) {
        assertThat(iterator.toMap(user -> user.age)).hasSize(11).containsKey(9);
      }
      try (var iterator = entityManager.iterate(UserModel.class, UserModel.forId(1))) {
        assertThat(iterator.unique()).extracting(user -> user.id).isEqualTo(1);
      }
      try (var iterator = entityManager.iterate(UserModel.class, Map.of("age", 999))) {
        assertThat(iterator.first()).isNull();
      }
      try (var iterator = entityManager.iterate(UserModel.class, Map.of("age", 999))) {
        assertThat(iterator.unique()).isNull();
      }
      try (var iterator = entityManager.iterate(UserModel.class)) {
        assertThatThrownBy(iterator::unique).isInstanceOf(IncorrectResultSizeDataAccessException.class);
      }
    }

  }

  @Nested
  class KeysetTests extends AbstractRepositoryManagerTests {

    @Override
    protected void prepareTestsData(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManagerTests.this.prepareTestsData(dbType, repositoryManager);
    }

    private static Map<String, Object> keysetKeys(ScrollPosition position) {
      Map<String, Object> keys = new HashMap<>();
      for (ScrollPosition.Entry entry : position.cursor()) {
        keys.put(entry.property(), entry.value());
      }
      return keys;
    }

    private static ScrollPosition position(ScrollPosition.Entry... entries) {
      return ScrollPosition.keyset(List.of(entries));
    }

    @ParameterizedRepositoryManagerTest
    void scrollIteratorTraversesAndResumes(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      if (dbType == DbType.HyperSQL) {
        entityManager.setPlatform(new HyperSQLPlatform());
      }
      List<UserModel> users = List.of(
              UserModel.male("same", 10), UserModel.male("other", 15),
              UserModel.male("same", 10), UserModel.male("same", 20),
              UserModel.male("same", 30));
      entityManager.persist(users);

      QueryCondition filter = new QueryBuilder() {
        @Override
        public OrderSpec resolveOrderByClause(EntityMetadata metadata) {
          return OrderSpec.asc("age");
        }
      }.add(Restrictions.equal("name"), "same");
      ScrollPageable pageable = ScrollPageable.of(2);
      Function<@Nullable ScrollPosition, Scroll<UserModel>> supplier =
              position -> entityManager.scroll(UserModel.class, filter, pageable.withPosition(position));

      List<Integer> ids = new ArrayList<>();
      ScrollIterator<UserModel> iterator = ScrollIterator.of(supplier);
      while (iterator.hasNext()) {
        ids.add(iterator.next().id);
      }
      assertThat(iterator.hasNext()).isFalse();
      assertThat(ids).containsExactly(users.get(0).id, users.get(2).id, users.get(3).id, users.get(4).id);

      ScrollPosition position = entityManager.scroll(UserModel.class, filter, pageable).position();
      List<Integer> resumedIds = new ArrayList<>();
      ScrollIterator<UserModel> resumed = ScrollIterator.of(supplier, position);
      while (resumed.hasNext()) {
        resumedIds.add(resumed.next().id);
      }
      assertThat(resumedIds).containsExactly(users.get(3).id, users.get(4).id);
    }

    @ParameterizedRepositoryManagerTest
    void keysetPage(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      if (dbType == DbType.HyperSQL) {
        entityManager.setPlatform(new HyperSQLPlatform());
      }
      entityManager.persist(List.of(
              UserModel.male("same", 10),
              UserModel.male("same", 10),
              UserModel.male("same", 20),
              UserModel.male("other", 30)
      ));

      for (Order direction : Order.values()) {
        OrderSpec order = OrderSpec.builder().orderBy("age", direction).build();
        QueryCondition ordered = new QueryBuilder() {
          @Override
          public OrderSpec resolveOrderByClause(EntityMetadata metadata) {
            return order;
          }
        }.add(Restrictions.equal("name"), "same");

        Scroll<UserModel> first = entityManager.scroll(UserModel.class, ordered, ScrollPageable.of(2));
        assertThat(first.rows()).hasSize(2);
        assertThat(first.isLast()).isFalse();
        assertThat(keysetKeys(first.position())).containsKeys("age", "id");

        Scroll<UserModel> second = entityManager.scroll(UserModel.class, ordered, ScrollPageable.of(2).withPosition(first.position()));
        assertThat(second.rows()).hasSize(1);
        assertThat(second.isLast()).isTrue();
        assertThat(second.rows().get(0).age).isEqualTo(direction == Order.ASC ? 20 : 10);
        assertThat(first.rows()).allMatch(user -> user.name.equals("same"));
        assertThat(first.rows().stream().map(user -> user.id).toList())
                .doesNotContain(second.rows().get(0).id);
        assertThat(first.rows().get(0).age).isEqualTo(direction == Order.ASC ? 10 : 20);
      }

      Scroll<UserModel> byIdFirst = entityManager.scroll(UserModel.class, ScrollPageable.of(2));
      assertThat(keysetKeys(byIdFirst.position())).containsOnlyKeys("id");
      assertThat(entityManager.scroll(UserModel.class, ScrollPageable.of(2).withPosition(byIdFirst.position())).rows()).hasSize(2);
      assertThatThrownBy(() -> entityManager.scroll(UserModel.class, ScrollPageable.of(2).withPosition(
              position(new ScrollPosition.Entry("age", 10, Order.ASC)))))
              .isInstanceOf(IllegalArgumentException.class);
      assertThatThrownBy(() -> entityManager.scroll(UserModel.class, entityManager.getEntityQueryFactories().createCondition(OrderSpec.asc("unknown")), ScrollPageable.of(2)))
              .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedRepositoryManagerTest
    void keysetPageBindsCursorAfterFilter(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      if (dbType == DbType.HyperSQL) {
        entityManager.setPlatform(new HyperSQLPlatform());
      }
      entityManager.persist(List.of(
              UserModel.male("same", 10),
              UserModel.male("same", 20),
              UserModel.male("same", 30)));

      QueryCondition filter = entityManager.getEntityQueryFactories().createCondition(Map.of("name", "same"));
      Scroll<UserModel> first = entityManager.scroll(UserModel.class, filter, ScrollPageable.of(1));
      Scroll<UserModel> second = entityManager.scroll(UserModel.class, filter, ScrollPageable.of(1).withPosition(first.position()));

      assertThat(first.rows()).singleElement().extracting(user -> user.age).isEqualTo(10);
      assertThat(second.rows()).singleElement().extracting(user -> user.age).isEqualTo(20);
    }

    @ParameterizedRepositoryManagerTest
    void keysetPageWithMultipleSortColumns(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      if (dbType == DbType.HyperSQL) {
        entityManager.setPlatform(new HyperSQLPlatform());
      }
      entityManager.persist(List.of(
              UserModel.male("a", 10), UserModel.male("b", 10),
              UserModel.male("b", 10), UserModel.male("c", 10), UserModel.male("d", 20)));

      OrderSpec order = OrderSpec.builder().asc("age").desc("name").build();
      QueryCondition condition = entityManager.getEntityQueryFactories().createCondition(order);
      List<String> names = new ArrayList<>();
      ScrollPosition position = null;
      Scroll<UserModel> page;
      do {
        page = entityManager.scroll(UserModel.class, condition, ScrollPageable.of(1).withPosition(position));
        page.rows().forEach(user -> names.add(user.name));
        if (!page.isLast()) {
          assertThat(keysetKeys(page.position())).containsKeys("age", "name", "id");
          position = page.position();
        }
      }
      while (!page.isLast());

      assertThat(names).containsExactly("c", "b", "b", "a", "d");
      assertThatThrownBy(() -> entityManager.scroll(UserModel.class, entityManager.getEntityQueryFactories().createCondition(OrderSpec.plain("LENGTH(name) DESC")),
              ScrollPageable.of(1))).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedRepositoryManagerTest
    void keysetPageWithoutIdUsesExplicitOrdering(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      if (dbType == DbType.HyperSQL) {
        entityManager.setPlatform(new HyperSQLPlatform());
      }
      repositoryManager.createNamedQuery("insert into t_user (name, age) values ('a', 10), ('b', 20), ('c', 30)").executeUpdate();

      QueryCondition ordered = entityManager.getEntityQueryFactories().createCondition(OrderSpec.asc("age"));
      Scroll<NoIdUser> first = entityManager.scroll(NoIdUser.class, ordered, ScrollPageable.of(1));
      Scroll<NoIdUser> second = entityManager.scroll(NoIdUser.class, ordered, ScrollPageable.of(1).withPosition(first.position()));

      assertThat(first.rows()).singleElement().extracting(user -> user.age).isEqualTo(10);
      assertThat(keysetKeys(first.position())).containsOnlyKeys("age");
      assertThat(second.rows()).singleElement().extracting(user -> user.age).isEqualTo(20);
      assertThatThrownBy(() -> entityManager.scroll(NoIdUser.class, ScrollPageable.of(1)))
              .isInstanceOf(IllegalArgumentException.class)
              .hasMessageContaining("entity ID or explicit unique ordering");
    }

    @ParameterizedRepositoryManagerTest
    void keysetPageUsesOrderByAnnotation(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      if (dbType == DbType.HyperSQL) {
        entityManager.setPlatform(new HyperSQLPlatform());
      }
      entityManager.persist(List.of(
              UserModel.male("a", 10), UserModel.male("b", 20), UserModel.male("c", 30)));

      Scroll<OrderByDescUser> first = entityManager.scroll(OrderByDescUser.class, ScrollPageable.of(1));
      Scroll<OrderByDescUser> second = entityManager.scroll(OrderByDescUser.class, ScrollPageable.of(1).withPosition(first.position()));

      assertThat(first.rows()).singleElement().extracting(user -> user.age).isEqualTo(30);
      assertThat(keysetKeys(first.position())).containsOnlyKeys("age");
      assertThat(second.rows()).singleElement().extracting(user -> user.age).isEqualTo(20);
    }

    @ParameterizedRepositoryManagerTest
    void keysetPageCompositeAnnotationTraversesTiesAndDirections(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      if (dbType == DbType.HyperSQL) {
        entityManager.setPlatform(new HyperSQLPlatform());
      }
      entityManager.persist(List.of(
              UserModel.male("b", 20), UserModel.male("a", 20),
              UserModel.male("a", 20), UserModel.male("c", 10), UserModel.male("a", 10)));

      List<String> names = new ArrayList<>();
      List<Integer> ids = new ArrayList<>();
      ScrollPosition position = null;
      Scroll<CompositeOrderByWithIdUser> page;
      do {
        page = entityManager.scroll(CompositeOrderByWithIdUser.class, ScrollPageable.of(1).withPosition(position));
        assertThat(page.rows()).hasSize(1);
        CompositeOrderByWithIdUser row = page.rows().get(0);
        names.add(row.age + ":" + row.name);
        ids.add(row.id);
        if (!page.isLast()) {
          assertThat(keysetKeys(page.position())).containsOnlyKeys("age", "name", "id");
          position = page.position();
        }
      }
      while (!page.isLast());

      assertThat(names).containsExactly("20:a", "20:a", "20:b", "10:a", "10:c");
      assertThat(ids).doesNotHaveDuplicates();
      assertThat(page.isLast()).isTrue();
    }

    @ParameterizedRepositoryManagerTest
    void keysetPageCompositeAnnotationWithoutId(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      if (dbType == DbType.HyperSQL) {
        entityManager.setPlatform(new HyperSQLPlatform());
      }
      repositoryManager.createNamedQuery("insert into t_user (name, age) values ('a', 20), ('b', 20), ('c', 10)").executeUpdate();

      Scroll<CompositeOrderByUser> first = entityManager.scroll(CompositeOrderByUser.class, ScrollPageable.of(1));
      Scroll<CompositeOrderByUser> second = entityManager.scroll(CompositeOrderByUser.class, ScrollPageable.of(1).withPosition(first.position()));
      Scroll<CompositeOrderByUser> third = entityManager.scroll(CompositeOrderByUser.class, ScrollPageable.of(1).withPosition(second.position()));

      assertThat(first.rows()).singleElement().extracting(user -> user.name).isEqualTo("a");
      assertThat(keysetKeys(first.position())).containsOnlyKeys("age", "name");
      assertThat(second.rows()).singleElement().extracting(user -> user.name).isEqualTo("b");
      assertThat(third.rows()).singleElement().extracting(user -> user.name).isEqualTo("c");
      assertThat(third.isLast()).isTrue();
    }

    @ParameterizedRepositoryManagerTest
    void keysetPageUsesCursorOrderWithoutDeclaredOrderAndRejectsInvalidProperties(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      if (dbType == DbType.HyperSQL) {
        entityManager.setPlatform(new HyperSQLPlatform());
      }

      repositoryManager.createNamedQuery("insert into t_user (name, age) values ('a', 20), ('b', 15), ('c', 10)").executeUpdate();
      Scroll<NoIdUser> page = entityManager.scroll(NoIdUser.class,
              ScrollPageable.of(1).withPosition(position(new ScrollPosition.Entry("age", 20, Order.DESC))));
      assertThat(page.rows()).singleElement().extracting(user -> user.age).isEqualTo(15);

      assertThatThrownBy(() -> entityManager.scroll(NoIdUser.class, ScrollPageable.of(1).withPosition(
              position(new ScrollPosition.Entry("unknown", 20, Order.DESC)))))
              .isInstanceOf(IllegalArgumentException.class)
              .hasMessageContaining("Unknown keyset sort property");
      assertThatThrownBy(() -> entityManager.scroll(NoIdUser.class, ScrollPageable.of(1).withPosition(position(
              new ScrollPosition.Entry("age", 20, Order.ASC),
              new ScrollPosition.Entry("age", 20, Order.DESC)))))
              .isInstanceOf(IllegalArgumentException.class)
              .hasMessageContaining("Duplicate keyset sort property");
    }

    @ParameterizedRepositoryManagerTest
    void conditionOrderingOverridesEntityOrderBy(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      if (dbType == DbType.HyperSQL) {
        entityManager.setPlatform(new HyperSQLPlatform());
      }
      entityManager.persist(List.of(UserModel.male("a", 10), UserModel.male("b", 20)));

      QueryCondition ascending = entityManager.getEntityQueryFactories().createCondition(OrderSpec.asc("age"));
      Scroll<OrderByDescUser> first = entityManager.scroll(OrderByDescUser.class, ascending, ScrollPageable.of(1));

      assertThat(first.rows()).singleElement().extracting(user -> user.age).isEqualTo(10);
      assertThat(keysetKeys(first.position())).containsOnlyKeys("age");
    }

    @ParameterizedRepositoryManagerTest
    void keysetPageWithExampleFiltersWithoutCursorProperties(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      if (dbType == DbType.HyperSQL) {
        entityManager.setPlatform(new HyperSQLPlatform());
      }
      entityManager.persist(List.of(
              UserModel.male("same", 10), UserModel.male("same", 10),
              UserModel.male("same", 20), UserModel.male("other", 30)));

      ExampleKeysetUser example = new ExampleKeysetUser();
      example.name = "same";

      Scroll<OrderByAgeUser> first = entityManager.scroll(OrderByAgeUser.class, example, ScrollPageable.of(2));
      assertThat(first.rows()).hasSize(2);
      assertThat(first.isLast()).isFalse();
      assertThat(keysetKeys(first.position())).containsOnlyKeys("age", "id");
      assertThat(example.name).isEqualTo("same");

      example.position = first.position();
      Scroll<OrderByAgeUser> second = entityManager.scroll(OrderByAgeUser.class, example, ScrollPageable.of(2));
      assertThat(second.rows()).singleElement().extracting(user -> user.age).isEqualTo(20);
      assertThat(second.isLast()).isTrue();

      example.position = null;
      Scroll<OrderByAgeUser> fromPageable = entityManager.scroll(OrderByAgeUser.class, example,
              ScrollPageable.of(2).withPosition(first.position()));
      assertThat(fromPageable.rows()).extracting(user -> user.id)
              .containsExactly(second.rows().get(0).id);

      example.position = first.position();
      assertThatThrownBy(() -> entityManager.scroll(OrderByAgeUser.class, example,
              ScrollPageable.of(2).withPosition(first.position())))
              .isInstanceOf(IllegalArgumentException.class)
              .hasMessageContaining("either the example or ScrollPageable");
    }

    @ParameterizedRepositoryManagerTest
    void keysetPageRejectsCursorFromDifferentOrdering(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      if (dbType == DbType.HyperSQL) {
        entityManager.setPlatform(new HyperSQLPlatform());
      }
      entityManager.persist(List.of(UserModel.male("a", 10), UserModel.male("b", 20)));

      QueryCondition descending = entityManager.getEntityQueryFactories().createCondition(OrderSpec.desc("age"));
      Scroll<UserModel> first = entityManager.scroll(UserModel.class, descending, ScrollPageable.of(1));
      QueryCondition ascending = entityManager.getEntityQueryFactories().createCondition(OrderSpec.asc("age"));
      assertThatThrownBy(() -> entityManager.scroll(UserModel.class, ascending,
              ScrollPageable.of(1).withPosition(first.position())))
              .isInstanceOf(IllegalArgumentException.class)
              .hasMessageContaining("does not match the query ordering");
      assertThatThrownBy(() -> entityManager.scroll(OrderByAgeUser.class,
              ScrollPageable.of(1).withPosition(first.position())))
              .isInstanceOf(IllegalArgumentException.class)
              .hasMessageContaining("does not match the query ordering");
    }

    @ParameterizedRepositoryManagerTest
    void keysetPageConditionOrderOverridesOrderBy(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      if (dbType == DbType.HyperSQL) {
        entityManager.setPlatform(new HyperSQLPlatform());
      }
      entityManager.persist(List.of(
              UserModel.male("a", 10), UserModel.male("b", 20), UserModel.male("c", 30)));

      OrderSpec order = OrderSpec.asc("age");
      QueryCondition condition = entityManager.getEntityQueryFactories().createCondition(order);
      Scroll<OrderByDescUser> first = entityManager.scroll(OrderByDescUser.class, condition, ScrollPageable.of(1));
      Scroll<OrderByDescUser> second = entityManager.scroll(OrderByDescUser.class, condition, ScrollPageable.of(1).withPosition(first.position()));

      assertThat(first.rows()).singleElement().extracting(user -> user.age).isEqualTo(10);
      assertThat(keysetKeys(first.position())).containsOnlyKeys("age");
      assertThat(second.rows()).singleElement().extracting(user -> user.age).isEqualTo(20);
    }

    @ParameterizedRepositoryManagerTest
    void keysetPageRejectsInvalidExplicitOrderEvenWithOrderBy(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      if (dbType == DbType.HyperSQL) {
        entityManager.setPlatform(new HyperSQLPlatform());
      }

      QueryCondition unknown = entityManager.getEntityQueryFactories().createCondition(OrderSpec.asc("unknown"));
      QueryCondition raw = entityManager.getEntityQueryFactories().createCondition(OrderSpec.plain("LENGTH(name) DESC"));
      assertThatThrownBy(() -> entityManager.scroll(OrderByDescUser.class, unknown, ScrollPageable.of(1)))
              .isInstanceOf(IllegalArgumentException.class)
              .hasMessageContaining("Unknown keyset sort property");
      assertThatThrownBy(() -> entityManager.scroll(OrderByDescUser.class, raw, ScrollPageable.of(1)))
              .isInstanceOf(IllegalArgumentException.class)
              .hasMessageContaining("not raw SQL fragments");
    }

    @ParameterizedRepositoryManagerTest
    void keysetPageRejectsRawOrderByClauseUnlessOverridden(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      if (dbType == DbType.HyperSQL) {
        entityManager.setPlatform(new HyperSQLPlatform());
      }
      entityManager.persist(List.of(UserModel.male("a", 10), UserModel.male("b", 20)));

      assertThatThrownBy(() -> entityManager.scroll(RawOrderByUser.class, ScrollPageable.of(1)))
              .isInstanceOf(IllegalArgumentException.class)
              .hasMessageContaining("not raw SQL fragments");
      QueryCondition ascending = entityManager.getEntityQueryFactories().createCondition(OrderSpec.asc("age"));
      Scroll<RawOrderByUser> first = entityManager.scroll(RawOrderByUser.class, ascending, ScrollPageable.of(1));
      assertThat(first.rows()).singleElement().extracting(user -> user.age).isEqualTo(10);
    }

    @ParameterizedRepositoryManagerTest
    void keysetPageConditionOrderWithFilter(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      if (dbType == DbType.HyperSQL) {
        entityManager.setPlatform(new HyperSQLPlatform());
      }
      entityManager.persist(List.of(
              UserModel.male("same", 10), UserModel.male("same", 20), UserModel.male("same", 30)));

      OrderSpec order = OrderSpec.desc("age");
      QueryCondition condition = new QueryBuilder() {
        @Override
        public OrderSpec resolveOrderByClause(EntityMetadata metadata) {
          return order;
        }
      }.add(Restrictions.equal("name"), "same");
      Scroll<UserModel> first = entityManager.scroll(UserModel.class, condition, ScrollPageable.of(1));
      Scroll<UserModel> second = entityManager.scroll(UserModel.class, condition,
              ScrollPageable.of(1).withPosition(first.position()));

      assertThat(first.rows()).singleElement().extracting(user -> user.age).isEqualTo(30);
      assertThat(second.rows()).singleElement().extracting(user -> user.age).isEqualTo(20);
    }

    @ParameterizedRepositoryManagerTest
    void keysetPageOrderSpecSourceKeepsExampleFilters(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      if (dbType == DbType.HyperSQL) {
        entityManager.setPlatform(new HyperSQLPlatform());
      }
      entityManager.persist(List.of(
              UserModel.male("same", 10), UserModel.male("same", 20),
              UserModel.male("other", 30)));

      OrderedUserSearch example = new OrderedUserSearch();
      example.name = "same";
      Scroll<UserModel> scroll = entityManager.scroll(UserModel.class, example, ScrollPageable.of(10));

      assertThat(scroll.rows()).extracting(user -> user.age).containsExactly(20, 10);
      assertThat(scroll.rows()).allMatch(user -> user.name.equals("same"));
    }

    @Test
    void orderByAnnotationProvidesKeysetOrdering() {
      EntityMetadata metadata = new DefaultEntityMetadataFactory().getEntityMetadata(CompositeOrderByUser.class);

      assertThat(metadata.getOrderSpec().toClause(Platform.generic())).isEqualTo("age DESC, name ASC");
    }

    @ParameterizedRepositoryManagerTest
    void keysetPageExampleSurvivesJsonHttpRoundTrip(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      if (dbType == DbType.HyperSQL) {
        entityManager.setPlatform(new HyperSQLPlatform());
      }
      entityManager.persist(List.of(
              UserModel.male("same", 10), UserModel.male("same", 10),
              UserModel.male("same", 20), UserModel.male("other", 30)));

      JsonMapper json = JsonMapper.builder().build();
      UserSearch firstRequest = json.readValue("{\"name\":\"same\"}", UserSearch.class);
      Scroll<UserModel> first = entityManager.scroll(UserModel.class, firstRequest, ScrollPageable.of(2));
      UserModel last = first.rows().get(first.rows().size() - 1);

      UserSearch nextRequest = new UserSearch();
      nextRequest.name = "same";
      nextRequest.age = last.age;
      nextRequest.id = last.id;
      UserSearch received = json.readValue(json.writeValueAsString(nextRequest), UserSearch.class);
      Scroll<UserModel> second = entityManager.scroll(UserModel.class, received, ScrollPageable.of(2));

      assertThat(first.rows()).hasSize(2);
      assertThat(second.rows()).singleElement().extracting(user -> user.age).isEqualTo(20);
      assertThat(second.isLast()).isTrue();
      assertThat(second.rows().get(0).id).isNotIn(first.rows().stream().map(user -> user.id).toList());
    }

    @ParameterizedRepositoryManagerTest
    void keysetPageBuildsPositionFromOrderByExample(DbType dbType, RepositoryManager repositoryManager) {
      DefaultEntityManager entityManager = new DefaultEntityManager(repositoryManager);
      if (dbType == DbType.HyperSQL) {
        entityManager.setPlatform(new HyperSQLPlatform());
      }
      entityManager.persist(List.of(
              UserModel.male("same", 10), UserModel.male("same", 10),
              UserModel.male("same", 20), UserModel.male("other", 30)));

      UserSearchOrderBy firstRequest = new UserSearchOrderBy();
      firstRequest.name = "same";
      Scroll<UserModel> first = entityManager.scroll(UserModel.class, firstRequest, ScrollPageable.of(2));
      UserModel last = first.rows().get(first.rows().size() - 1);

      UserSearchOrderBy nextRequest = new UserSearchOrderBy();
      nextRequest.name = "same";
      nextRequest.age = last.age;
      nextRequest.id = last.id;
      JsonMapper json = JsonMapper.builder().build();
      UserSearchOrderBy received = json.readValue(json.writeValueAsString(nextRequest), UserSearchOrderBy.class);
      Scroll<UserModel> second = entityManager.scroll(UserModel.class, received, ScrollPageable.of(2));

      assertThat(first.rows()).hasSize(2).allMatch(user -> user.name.equals("same"));
      assertThat(second.rows()).singleElement().extracting(user -> user.age).isEqualTo(20);
      assertThat(second.isLast()).isTrue();
    }

    @infra.persistence.annotation.Table("t_user")
    static class OrderByDescUser {
      @OrderBy(Order.DESC)
      public Integer age;
      public String name;
    }

    @EntityRef(UserModel.class)
    public static class ExampleKeysetUser implements ScrollPositionSource {
      public String name;

      @Transient
      public @Nullable ScrollPosition position;

      @Override
      public @Nullable ScrollPosition scrollPosition() {
        return position;
      }
    }

    @EntityRef(UserModel.class)
    public static class UserSearch implements ScrollPositionSource {

      public String name;

      public Integer age;

      public Integer id;

      @Override
      public ScrollPosition scrollPosition() {
        return ScrollPosition.builder()
                .asc("age", age)
                .asc("id", id)
                .build();
      }
    }

    @EntityRef(UserModel.class)
    public static class UserSearchOrderBy {

      public String name;

      @OrderBy(order = 2)
      public Integer id;

      @OrderBy(order = 1)
      public Integer age;
    }

    @EntityRef(UserModel.class)
    public static class OrderedUserSearch implements OrderSpecSource {

      public String name;

      @Override
      public OrderSpec orderSpec() {
        return OrderSpec.desc("age");
      }
    }

    @EntityRef(UserModel.class)
    static class OrderByAgeUser {
      @Id
      public Integer id;
      @OrderBy
      public Integer age;
      public String name;
    }

    @infra.persistence.annotation.Table("t_user")
    static class CompositeOrderByUser {
      @OrderBy(value = Order.DESC, order = 0)
      public Integer age;
      @OrderBy(order = 1)
      public String name;
    }

    @EntityRef(UserModel.class)
    static class CompositeOrderByWithIdUser {
      @Id
      public Integer id;
      @OrderBy(value = Order.DESC, order = 0)
      public Integer age;
      @OrderBy(order = 1)
      public String name;
    }

    @infra.persistence.annotation.Table("t_user")
    @OrderByClause("LENGTH(name) DESC")
    static class RawOrderByUser {
      public Integer age;
      public String name;
    }

    @infra.persistence.annotation.Table("t_user")
    static class NoIdUser {
      public Integer age;
      public String name;
    }

  }

  public static void createData(DefaultEntityManager entityManager) {
    UserModel userModel = UserModel.male("TODAY", 9);

    List<Object> entities = new ArrayList<>();
    entities.add(userModel);

    for (int i = 0; i < 10; i++) {
      entities.add(UserModel.male("TODAY", 10 + i));
    }

    entityManager.persist(entities);
  }

  @EntityRef(UserModel.class)
  static class UserName implements UpdateStrategySource {

    @Nullable
    final Integer id;

    final String name;

    UserName(@Nullable Integer id, String name) {
      this.id = id;
      this.name = name;
    }

    @Override
    public PropertyUpdateStrategy updateStrategy() {
      return PropertyUpdateStrategy.noneNull();
    }

  }

  @EntityRef(UserModel.class)
  static class UserAge implements PropertyUpdateStrategy {

    @UpdateBy
    final String name;

    final int age;

    UserAge(String name, int age) {
      this.name = name;
      this.age = age;
    }

    @Override
    public boolean shouldUpdate(Object entity, EntityProperty property) {
      return noneNull().shouldUpdate(entity, property);
    }
  }

  @EntityRef(UserModel.class)
  static class UserFailed {
    String name;
  }

  @Retention(RetentionPolicy.RUNTIME)
  @Target({ ElementType.METHOD, ElementType.FIELD })
  public @interface HasText {

  }

  static class UserForm {

    @Id
    @Column("id")
    Integer userId;

    @Where("name = ?")
    String name;

    @Nullable
    @Where(operator = "=")
    Integer age;

    @Where("birthday >= ?")
    LocalDate birthdayBegin;

    @Where("birthday <= ?")
    LocalDate birthdayEnd;

  }

  static class HyperSQLPlatform extends GenericPlatform {

  }

}
