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

package infra.util;

import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;

import infra.core.annotation.AnnotationAwareOrderComparator;
import infra.lang.Modifiable;
import infra.lang.Unmodifiable;
import infra.logging.LogMessage;
import infra.logging.Logger;
import infra.logging.LoggerFactory;

import static infra.util.function.SupplierUtils.always;

/**
 * The {@code InfraStrategies} class provides utility methods for managing
 * properties and flags, allowing programmatic access and modification of
 * system or local property values. This class is designed to simplify the
 * handling of configuration settings in an application.
 *
 * <p>General purpose strategy loading mechanism for internal use within the framework.
 * <p>Reads a {@code META-INF/infra.strategies} file from the root of the library classpath,
 * and also allows for programmatically setting properties through {@link #setProperty}.
 * When checking a property, local entries are being checked first, then falling back
 * to JVM-level system properties through a {@link System#getProperty} check.
 *
 * <p>Properties can be retrieved, set, or overridden programmatically, with
 * support for fallback to JVM-level system properties when necessary. The
 * class also supports parsing integer values from property strings using
 * various numeric formats.</p>
 *
 * <p><b>Usage Examples:</b></p>
 *
 * Retrieving a flag:
 * <pre>{@code
 * boolean isEnabled = InfraStrategies.getFlag("feature.enabled");
 * }</pre>
 *
 * Setting a local flag programmatically:
 * <pre>{@code
 * InfraStrategies.setFlag("feature.enabled");
 * }</pre>
 *
 * Retrieving a property value with a default fallback:
 * <pre>{@code
 * String timeout = InfraStrategies.getProperty("timeout", "30");
 * }</pre>
 *
 * Parsing an integer property value:
 * <pre>{@code
 * int timeoutValue = InfraStrategies.getInt("timeout", 30);
 * }</pre>
 *
 * Overriding a property value programmatically:
 * <pre>{@code
 * InfraStrategies.setProperty("timeout", "60");
 * }</pre>
 *
 * Checking if a property is explicitly set:
 * <pre>{@code
 * Boolean isSet = InfraStrategies.checkFlag("debug.mode");
 * }</pre>
 *
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class InfraStrategies {

  private static final Logger log = LoggerFactory.getLogger(InfraStrategies.class);

  /**
   * The constant {@code STRATEGIES_LOCATION} specifies the default location
   * where strategy configuration files are stored. This location is typically
   * used by the application to load pluggable strategies dynamically at runtime.
   * <p>
   * The value of this constant is {@code "META-INF/infra.strategies"}. It is
   * expected that the file at this location contains a list of fully qualified
   * class names, each representing a strategy implementation.
   * <p>
   * Ensure that the file exists in the classpath under the specified location
   * and follows the expected format for proper functionality.
   */
  public static final String STRATEGIES_LOCATION = "META-INF/infra.strategies";

  static final ConcurrentReferenceHashMap<ClassLoader, Map<String, InfraStrategies>>
          strategiesCache = new ConcurrentReferenceHashMap<>();

  private static final String PROPERTIES_RESOURCE_LOCATION = "infra.properties";

  // local application properties file
  private static final Properties localProperties = new Properties();

  static {
    try {
      ClassLoader cl = InfraStrategies.class.getClassLoader();
      URL url = (cl != null ? cl.getResource(PROPERTIES_RESOURCE_LOCATION) :
              ClassLoader.getSystemResource(PROPERTIES_RESOURCE_LOCATION));
      if (url != null) {
        try (InputStream is = url.openStream()) {
          localProperties.load(is);
        }
      }
    }
    catch (IOException ex) {
      log.error("Could not load 'infra.properties' file from local classpath: " + ex, ex);
    }
  }

  /**
   * Retrieve the flag for the given property key.
   *
   * @param key the property key
   * @return {@code true} if the property is set to "true", {@code} false
   * otherwise
   */
  public static boolean getFlag(String key) {
    String property = getProperty(key);
    return Boolean.parseBoolean(property);
  }

  /**
   * Retrieve the flag for the given property key.
   * <p>
   * If there isn't a key returns defaultFlag
   * </p>
   *
   * @param key the property key
   * @return {@code true} if the property is set to "true", {@code} false
   * otherwise ,If there isn't a key returns defaultFlag
   */
  public static boolean getFlag(String key, boolean defaultFlag) {
    String property = getProperty(key);
    return StringUtils.isEmpty(property) ? defaultFlag : Boolean.parseBoolean(property);
  }

  /**
   * Programmatically set a local flag to "true", overriding an
   * entry in the {@link #PROPERTIES_RESOURCE_LOCATION} file (if any).
   *
   * @param key the property key
   */
  public static void setFlag(String key) {
    localProperties.put(key, Boolean.TRUE.toString());
  }

  /**
   * Retrieve the flag for the given property key, returning {@code null}
   * instead of {@code false} in case of no actual flag set.
   *
   * @param key the property key
   * @return {@code true} if the property is set to the string "true"
   * (ignoring case), {@code} false if it is set to any other value,
   * {@code null} if it is not set at all
   */
  public static @Nullable Boolean checkFlag(String key) {
    String flag = getProperty(key);
    return flag != null ? Boolean.valueOf(flag) : null;
  }

  /**
   * Programmatically set a local property, overriding an entry in the
   * {@link #PROPERTIES_RESOURCE_LOCATION} file (if any).
   *
   * @param key the property key
   * @param value the associated property value, or {@code null} to reset it
   */
  public static void setProperty(String key, @Nullable String value) {
    if (value != null) {
      localProperties.setProperty(key, value);
    }
    else {
      localProperties.remove(key);
    }
  }

  /**
   * Retrieves the value of the specified property key. This method first attempts
   * to fetch the property from a local properties store. If the property is not
   * found, it falls back to retrieving it from the system properties. If both
   * attempts fail, the method returns {@code null}.
   *
   * @param key the name of the property to retrieve; must not be {@code null}
   * @return the value of the property, or {@code null} if the property is not
   * found in either the local properties store or system properties
   */
  public static @Nullable String getProperty(String key) {
    String value = localProperties.getProperty(key);

    if (value == null) {
      try {
        value = System.getProperty(key);
      }
      catch (Throwable ex) {
        log.warn("Could not retrieve system property '{}': {}", key, ex.toString());
      }
    }

    return value;
  }

  /**
   * Retrieve the property value for the given key, checking local
   * properties first and falling back to JVM-level system properties.
   *
   * @param key the name of the system property.
   * @param def a default value.
   * @return the string value of the system property,
   * or the default value if there is no property with that key.
   * @see #setProperty
   * @see java.lang.System#getProperties()
   */
  public static String getProperty(String key, String def) {
    String property = getProperty(key);
    if (property == null) {
      property = def;
    }
    return property;
  }

  /**
   * Determines the integer value of the property with the specified name.
   *
   * <p>The first argument is treated as the name of a infra.properties or
   * system property. properties are accessible through the {@link #getProperty(java.lang.String)}
   * method. The string value of this property is then interpreted as an integer
   * value using the grammar supported by {@link Integer#decode decode} and
   * an {@code Integer} object representing this value is returned.
   *
   * <p>If there is no property with the specified name, if the
   * specified name is empty or {@code null}, or if the property
   * does not have the correct numeric format, then {@code null} is
   * returned.
   *
   * <p>In other words, this method returns an {@code Integer}
   * object equal to the value of:
   *
   * <blockquote>
   * {@code getInteger(nm, null)}
   * </blockquote>
   *
   * @param key property name.
   * @return the {@code Integer} value of the property.
   * @throws SecurityException for the same reasons as
   * {@link System#getProperty(String) System.getProperty}
   * @see java.lang.System#getProperty(java.lang.String)
   * @see java.lang.System#getProperty(java.lang.String, java.lang.String)
   */
  public static @Nullable Integer getInteger(String key) {
    return getInteger(key, null);
  }

  /**
   * Determines the integer value of the system property with the
   * specified name.
   *
   * <p>The first argument is treated as the name of a infra.properties or
   * system property. properties are accessible through the {@link #getProperty(java.lang.String)}
   * method. The string value of this property is then interpreted as an integer
   * value using the grammar supported by {@link Integer#decode decode} and
   * an {@code Integer} object representing this value is returned.
   *
   * <p>The second argument is the default value. An {@code Integer} object
   * that represents the value of the second argument is returned if there
   * is no property of the specified name, if the property does not have
   * the correct numeric format, or if the specified name is empty or
   * {@code null}.
   *
   * <p>In other words, this method returns an {@code Integer} object
   * equal to the value of:
   *
   * <blockquote>
   * {@code getInteger(nm, new Integer(val))}
   * </blockquote>
   *
   * but in practice it may be implemented in a manner such as:
   *
   * <blockquote><pre>
   * Integer result = getInteger(nm, null);
   * return (result == null) ? new Integer(val) : result;
   * </pre></blockquote>
   *
   * to avoid the unnecessary allocation of an {@code Integer}
   * object when the default value is not needed.
   *
   * @param key property name.
   * @param val default value.
   * @return the {@code Integer} value of the property.
   * @throws SecurityException for the same reasons as
   * {@link System#getProperty(String) System.getProperty}
   * @see java.lang.System#getProperty(java.lang.String)
   * @see java.lang.System#getProperty(java.lang.String, java.lang.String)
   */
  public static int getInt(String key, int val) {
    Integer result = getInteger(key, null);
    return result == null ? val : result;
  }

  /**
   * Returns the integer value of the property with the
   * specified name.
   * <p>The first argument is treated as the name of a infra.properties or
   * system property. properties are accessible through the {@link #getProperty(java.lang.String)}
   * method. The string value of this property is then interpreted as an integer
   * value using the grammar supported by {@link Integer#decode decode} and
   * an {@code Integer} object representing this value is returned.
   * <p>
   * in summary:
   *
   * <ul><li>If the property value begins with the two ASCII characters
   *         {@code 0x} or the ASCII character {@code #}, not
   *      followed by a minus sign, then the rest of it is parsed as a
   *      hexadecimal integer exactly as by the method
   *      {@link Integer#valueOf(java.lang.String, int)} with radix 16.
   * <li>If the property value begins with the ASCII character
   *     {@code 0} followed by another character, it is parsed as an
   *     octal integer exactly as by the method
   *     {@link Integer#valueOf(java.lang.String, int)} with radix 8.
   * <li>Otherwise, the property value is parsed as a decimal integer
   * exactly as by the method {@link Integer#valueOf(java.lang.String, int)}
   * with radix 10.
   * </ul>
   *
   * <p>The second argument is the default value. The default value is
   * returned if there is no property of the specified name, if the
   * property does not have the correct numeric format, or if the
   * specified name is empty or {@code null}.
   *
   * @param key property name.
   * @param val default value.
   * @return the {@code Integer} value of the property.
   * {@link System#getProperty(String) System.getProperty}
   * @see System#getProperty(java.lang.String)
   * @see System#getProperty(java.lang.String, java.lang.String)
   * @see Integer#decode(String)
   */
  public static @Nullable Integer getInteger(String key, @Nullable Integer val) {
    try {
      String v = getProperty(key);
      if (v != null) {
        try {
          return Integer.decode(v);
        }
        catch (NumberFormatException ignored) {
        }
      }
    }
    catch (IllegalArgumentException | NullPointerException ignored) {
    }
    return val;
  }

  /**
   * Determines the {@code long} value of the system property
   * with the specified name.
   *
   * <p>The first argument is treated as the name of a infra.properties or
   * system property. properties are accessible through the {@link #getProperty(java.lang.String)}
   * method. The string value of this property is then interpreted as an integer
   * value using the grammar supported by {@link Integer#decode decode} and
   * an {@code Integer} object representing this value is returned.
   *
   * <p>If there is no property with the specified name, if the
   * specified name is empty or {@code null}, or if the property
   * does not have the correct numeric format, then {@code null} is
   * returned.
   *
   * <p>In other words, this method returns a {@code Long} object
   * equal to the value of:
   *
   * <blockquote>
   * {@code getLong(nm, null)}
   * </blockquote>
   *
   * @param nm property name.
   * @return the {@code Long} value of the property.
   * @throws SecurityException for the same reasons as
   * {@link System#getProperty(String) System.getProperty}
   * @see java.lang.System#getProperty(java.lang.String)
   * @see java.lang.System#getProperty(java.lang.String, java.lang.String)
   */
  public static @Nullable Long getLong(String nm) {
    return getLong(nm, null);
  }

  /**
   * Determines the {@code long} value of the system property
   * with the specified name.
   *
   * <p>The first argument is treated as the name of a infra.properties or
   * system property. properties are accessible through the {@link #getProperty(java.lang.String)}
   * method. The string value of this property is then interpreted as an integer
   * value using the grammar supported by {@link Integer#decode decode} and
   * an {@code Integer} object representing this value is returned.
   *
   * <p>The second argument is the default value. A {@code Long} object
   * that represents the value of the second argument is returned if there
   * is no property of the specified name, if the property does not have
   * the correct numeric format, or if the specified name is empty or null.
   *
   * <p>In other words, this method returns a {@code Long} object equal
   * to the value of:
   *
   * <blockquote>
   * {@code getLong(nm, new Long(val))}
   * </blockquote>
   *
   * but in practice it may be implemented in a manner such as:
   *
   * <blockquote><pre>
   * Long result = getLong(nm, null);
   * return (result == null) ? new Long(val) : result;
   * </pre></blockquote>
   *
   * to avoid the unnecessary allocation of a {@code Long} object when
   * the default value is not needed.
   *
   * @param key property name.
   * @param val default value.
   * @return the {@code Long} value of the property.
   * @throws SecurityException for the same reasons as
   * {@link System#getProperty(String) System.getProperty}
   * @see java.lang.System#getProperty(java.lang.String)
   * @see java.lang.System#getProperty(java.lang.String, java.lang.String)
   */
  public static long getLong(String key, long val) {
    Long result = getLong(key, null);
    return result == null ? val : result;
  }

  /**
   * Returns the {@code long} value of the system property with the specified name.
   * <p>The first argument is treated as the name of an infra.properties or
   * system property. properties are accessible through the {@link #getProperty(java.lang.String)}
   * method. The string value of this property is then interpreted as an integer
   * value using the grammar supported by {@link Integer#decode decode} and
   * an {@code Integer} object representing this value is returned.
   * <p>
   * in summary:
   *
   * <ul>
   * <li>If the property value begins with the two ASCII characters
   * {@code 0x} or the ASCII character {@code #}, not followed by
   * a minus sign, then the rest of it is parsed as a hexadecimal integer
   * exactly as for the method {@link Long#valueOf(java.lang.String, int)}
   * with radix 16.
   * <li>If the property value begins with the ASCII character
   * {@code 0} followed by another character, it is parsed as
   * an octal integer exactly as by the method {@link
   * Long#valueOf(java.lang.String, int)} with radix 8.
   * <li>Otherwise the property value is parsed as a decimal
   * integer exactly as by the method
   * {@link Long#valueOf(java.lang.String, int)} with radix 10.
   * </ul>
   *
   * <p>Note that, in every case, neither {@code L}
   * ({@code '\u005Cu004C'}) nor {@code l}
   * ({@code '\u005Cu006C'}) is permitted to appear at the end
   * of the property value as a type indicator, as would be
   * permitted in Java programming language source code.
   *
   * <p>The second argument is the default value. The default value is
   * returned if there is no property of the specified name, if the
   * property does not have the correct numeric format, or if the
   * specified name is empty or {@code null}.
   *
   * @param key property name.
   * @param val default value.
   * @return the {@code Long} value of the property.
   * @throws SecurityException for the same reasons as
   * {@link System#getProperty(String) System.getProperty}
   * @see System#getProperty(java.lang.String)
   * @see System#getProperty(java.lang.String, java.lang.String)
   */
  public static @Nullable Long getLong(String key, @Nullable Long val) {
    try {
      String v = getProperty(key);
      if (v != null) {
        try {
          return Long.decode(v);
        }
        catch (NumberFormatException ignored) {
        }
      }
    }
    catch (IllegalArgumentException | NullPointerException ignored) {
    }

    return val;
  }

  //---------------------------------------------------------------------
  // Strategies
  //---------------------------------------------------------------------

  private final ClassLoader classLoader;

  private final Map<String, List<String>> strategies;

  /**
   * Create a new {@link InfraStrategies} instance.
   *
   * @param classLoader the classloader used to instantiate the factories
   * @param strategies a map of strategy class name to implementation class names
   */
  protected InfraStrategies(ClassLoader classLoader, Map<String, List<String>> strategies) {
    this.classLoader = classLoader;
    this.strategies = strategies;
  }

  /**
   * Reads strategies from a given {@link Properties} object and populates a {@link MultiValueMap}
   * with the key-value pairs. Each value in the properties is split into a list of strings,
   * trimmed of whitespace, and added to the map under the corresponding key.
   *
   * <p>This method is useful for loading configuration data where multiple strategies are
   * associated with a single key. For example, it can be used to parse a properties file
   * containing deployment strategies for different environments.
   *
   * <p>Example usage:
   * <pre>{@code
   *   Properties properties = new Properties();
   *   properties.setProperty("env", "dev,test");
   *   properties.setProperty("region", "us-east-1, us-west-2 ");
   *
   *   MultiValueMap<String, String> strategies = new LinkedMultiValueMap<>();
   *   readStrategies(strategies, properties);
   *
   *   System.out.println(strategies); // Output: {env=[dev, test], region=[us-east-1, us-west-2]}
   * }</pre>
   *
   * @param strategies the {@link MultiValueMap} to populate with the parsed strategies.
   * Keys are derived from the properties keys, and values are lists
   * of trimmed strategy strings.
   * @param properties the {@link Properties} object containing the raw key-value pairs
   * to be processed. Each value is expected to be a comma-separated string.
   * @throws NullPointerException if either {@code strategies} or {@code properties} is null.
   */
  public static void readStrategies(MultiValueMap<String, String> strategies, Properties properties) {
    for (Map.Entry<Object, Object> entry : properties.entrySet()) {
      Object key = entry.getKey();
      Object value = entry.getValue();
      if (key != null && value != null) {
        // split as string list
        var strategyValues = StringUtils.commaDelimitedListToStringArray(value.toString());
        for (String strategyValue : strategyValues) {
          strategyValue = strategyValue.trim(); // trim whitespace
          if (StringUtils.isNotEmpty(strategyValue)) {
            strategies.add(key.toString(), strategyValue);
          }
        }
      }
    }
  }

  /**
   * Load and instantiate the strategy implementations of the given type from
   * {@value #STRATEGIES_LOCATION}, using the configured class loader
   * and a default argument resolver that expects a no-arg constructor.
   * <p>The returned factories are sorted through {@link AnnotationAwareOrderComparator}.
   * <p>If a custom instantiation strategy is required, use {@code load(...)}
   * with a custom {@link ArgumentResolver ArgumentResolver} and/or
   * {@link FailureHandler FailureHandler}.
   * <p> if duplicate implementation class names are
   * discovered for a given strategy type, only one instance of the duplicated
   * implementation type will be instantiated.
   *
   * @param strategyType the interface or abstract class representing the strategy
   * @return Returns strategy object list that can be modified
   * @throws IllegalArgumentException if any strategy implementation class cannot
   * be loaded or if an error occurs while instantiating any strategy
   */
  @Modifiable
  public <T> List<T> load(Class<T> strategyType) {
    return load(strategyType, (ArgumentResolver) null, null);
  }

  /**
   * Load and instantiate the strategy implementations of the given type from
   * {@value #STRATEGIES_LOCATION}, using the configured class loader
   * and the given argument resolver.
   * <p>The returned factories are sorted through {@link AnnotationAwareOrderComparator}.
   * <p>If duplicate implementation class names are
   * discovered for a given strategy type, only one instance of the duplicated
   * implementation type will be instantiated.
   *
   * @param strategyType the interface or abstract class representing the strategy
   * @param argumentResolver strategy used to resolve constructor arguments by their type
   * @return Returns strategy object list that can be modified
   * @throws IllegalArgumentException if any strategy implementation class cannot
   * be loaded or if an error occurs while instantiating any strategy
   */
  @Modifiable
  public <T> List<T> load(Class<T> strategyType, @Nullable ArgumentResolver argumentResolver) {
    return load(strategyType, argumentResolver, null);
  }

  /**
   * Load and instantiate the strategy implementations of the given type from
   * {@value #STRATEGIES_LOCATION}, using the configured class loader
   * and the given argument resolver.
   * <p>The returned factories are sorted through {@link AnnotationAwareOrderComparator}.
   * <p>If duplicate implementation class names are
   * discovered for a given strategy type, only one instance of the duplicated
   * implementation type will be instantiated.
   *
   * @param strategyType the interface or abstract class representing the strategy
   * @param instantiator strategy used it to instantiate instance
   * @return Returns strategy object list that can be modified
   * @throws IllegalArgumentException if any strategy implementation class cannot
   * be loaded or if an error occurs while instantiating any strategy
   */
  @Modifiable
  public <T> List<T> load(Class<T> strategyType, ClassInstantiator instantiator) {
    return load(strategyType, instantiator, null);
  }

  /**
   * Load and instantiate the strategy implementations of the given type from
   * {@value #STRATEGIES_LOCATION}, using the configured class loader
   * with custom failure handling provided by the given failure handler.
   * <p>The returned factories are sorted through {@link AnnotationAwareOrderComparator}.
   * <p>If duplicate implementation class names are
   * discovered for a given strategy type, only one instance of the duplicated
   * implementation type will be instantiated.
   * <p>For any strategy implementation class that cannot be loaded or error that
   * occurs while instantiating it, the given failure handler is called.
   *
   * @param strategyType the interface or abstract class representing the strategy
   * @param failureHandler strategy used to handle strategy instantiation failures
   * @return Returns strategy object list that can be modified
   */
  @Modifiable
  public <T> List<T> load(Class<T> strategyType, @Nullable FailureHandler failureHandler) {
    return load(strategyType, (ArgumentResolver) null, failureHandler);
  }

  /**
   * Load and instantiate the strategy implementations of the given type from
   * {@value #STRATEGIES_LOCATION}, using the configured class loader,
   * the given argument resolver, and custom failure handling provided by the given
   * failure handler.
   * <p>The returned factories are sorted through {@link AnnotationAwareOrderComparator}.
   * <p>If duplicate implementation class names are
   * discovered for a given strategy type, only one instance of the duplicated
   * implementation type will be instantiated.
   * <p>For any strategy implementation class that cannot be loaded or error that
   * occurs while instantiating it, the given failure handler is called.
   *
   * @param strategyType the interface or abstract class representing the strategy
   * @param resolver strategy used to resolve constructor arguments by their type
   * @param failureHandler strategy used to handle strategy instantiation failures
   * @return Returns strategy object list that can be modified
   */
  @Modifiable
  public <T> List<T> load(Class<T> strategyType, @Nullable ArgumentResolver resolver, @Nullable FailureHandler failureHandler) {
    var instantiator = new DefaultInstantiator(resolver);
    return load(strategyType, instantiator, failureHandler);
  }

  /**
   * Load and instantiate the strategy implementations of the given type from
   * {@value #STRATEGIES_LOCATION}, using the configured class loader,
   * the given argument resolver, and custom failure handling provided by the given
   * failure handler.
   * <p>The returned factories are sorted through {@link AnnotationAwareOrderComparator}.
   * <p>If duplicate implementation class names are
   * discovered for a given strategy type, only one instance of the duplicated
   * implementation type will be instantiated.
   * <p>For any strategy implementation class that cannot be loaded or error that
   * occurs while instantiating it, the given failure handler is called.
   *
   * @param strategyType the interface or abstract class representing the strategy
   * @param instantiator strategy used it to instantiate instance
   * @param failureHandler strategy used to handle strategy instantiation failures
   * @return Returns strategy object list that can be modified
   */
  @Modifiable
  public <T> List<T> load(Class<T> strategyType, ClassInstantiator instantiator, @Nullable FailureHandler failureHandler) {
    Assert.notNull(strategyType, "'strategyType' is required");
    Assert.notNull(instantiator, "'instantiator' is required");

    List<String> implementationNames = getStrategyNames(strategyType);
    if (log.isTraceEnabled()) {
      log.trace("Loaded [{}] names: {}", strategyType.getName(), implementationNames);
    }

    var result = new ArrayList<T>(implementationNames.size());
    if (failureHandler == null) {
      failureHandler = FailureHandler.throwing();
    }
    for (String implementationName : implementationNames) {
      T strategy = instantiateStrategy(implementationName, strategyType, instantiator, failureHandler);
      if (strategy != null) {
        result.add(strategy);
      }
    }

    for (var provider : loadServiceProviders(strategyType)) {
      T strategy = instantiateStrategy(provider.type(), strategyType, instantiator, failureHandler);
      if (strategy != null) {
        result.add(strategy);
      }
    }

    AnnotationAwareOrderComparator.sort(result);
    return result;
  }

  // private stuff

  /**
   * Loads service providers for the specified strategy type using the JDK's ServiceLoader.
   * This method attempts to load and stream the service providers associated with the given
   * strategy type using the configured class loader. If a {@link ServiceConfigurationError}
   * occurs during the loading process, an empty list is returned.
   *
   * @param <T> the type of the strategy
   * @param strategyType the class object representing the strategy type
   * @return a list of {@link ServiceLoader.Provider} instances for the given strategy type,
   * or an empty list if an error occurs
   */
  private <T> List<ServiceLoader.Provider<T>> loadServiceProviders(Class<T> strategyType) {
    try {
      return ServiceLoader.load(strategyType, classLoader).stream().toList();
    }
    catch (ServiceConfigurationError e) {
      log.warn("Failed to load service providers for strategy type: {}", strategyType.getName(), e);
      return List.of();
    }
  }

  @Unmodifiable
  private List<String> getStrategyNames(String strategyKey) {
    return strategies.getOrDefault(strategyKey, Collections.emptyList());
  }

  @Unmodifiable
  private List<String> getStrategyNames(Class<?> strategyType) {
    return getStrategyNames(strategyType.getName());
  }

  protected <T> @Nullable T instantiateStrategy(String implementationName, Class<T> type,
          ClassInstantiator instantiator, FailureHandler failureHandler) {
    try {
      Class<T> implementation = ClassUtils.forName(implementationName, classLoader);
      if (!type.isAssignableFrom(implementation)) {
        throw new IllegalArgumentException(
                "Class [%s] is not assignable to strategy type [%s]".formatted(implementationName, type.getName()));
      }

      return instantiateStrategy(implementation, type, instantiator, failureHandler);
    }
    catch (Throwable ex) {
      failureHandler.handleFailure(type, implementationName, ex);
      return null;
    }
  }

  private <T> @Nullable T instantiateStrategy(Class<? extends T> implementation, Class<T> type,
          ClassInstantiator instantiator, FailureHandler failureHandler) {
    try {
      return instantiator.instantiate(implementation);
    }
    catch (Throwable ex) {
      failureHandler.handleFailure(type, implementation.getName(), ex);
      return null;
    }
  }

  // Static

  /**
   * get first strategy
   *
   * @see #find(Class)
   */
  @Nullable
  public static String findFirst(String strategyKey) {
    return CollectionUtils.firstElement(findNames(strategyKey, null));
  }

  /**
   * Finds the first instance of the specified strategy class using the default
   * class loader. If no instance is found and a default value supplier is provided,
   * the supplier's value will be returned.
   *
   * <p>Example usage:
   * <pre>{@code
   * MyStrategy strategy = findFirst(MyStrategy.class, () -> new DefaultMyStrategy());
   * if (strategy != null) {
   *   strategy.execute();
   * }
   * }</pre>
   *
   * @param <T> the type of the strategy class to find
   * @param strategyClass the class object representing the strategy type to search for;
   * must not be null
   * @param defaultValue a supplier providing a default value if no instance is found;
   * can be null if no default is required
   * @return the first instance of the specified strategy class, or the default value
   * provided by the supplier if no instance is found and the supplier is non-null;
   * returns null if neither is available
   */
  @Nullable
  public static <T> T findFirst(Class<T> strategyClass, @Nullable Supplier<T> defaultValue) {
    T first = CollectionUtils.firstElement(find(strategyClass, (ClassLoader) null));
    if (first == null && defaultValue != null) {
      return defaultValue.get();
    }
    return first;
  }

  /**
   * Finds and returns a list of implementations of the specified strategy class.
   * This method searches for all classes that extend or implement the given
   * {@code strategyClass} and returns instances of them. If no implementations
   * are found, an empty list is returned.
   *
   * <p>Example usage:
   * <pre>{@code
   * List<MyStrategy> strategies = find(MyStrategy.class);
   * for (MyStrategy strategy : strategies) {
   *   strategy.execute();
   * }
   * }</pre>
   *
   * <p>This method internally delegates the search to an overloaded version of
   * {@code find} with an additional {@code ClassLoader} parameter, passing
   * {@code null} as the class loader.
   *
   * @param <T> the type of the strategy class
   * @param strategyClass the class object representing the strategy interface
   * or abstract class to search for implementations of
   * @return a list of instances of classes that implement or extend
   * the specified strategy class; an empty list if no implementations are found
   */
  @Modifiable
  public static <T> List<T> find(Class<T> strategyClass) {
    return find(strategyClass, (ClassLoader) null);
  }

  /**
   * Load and instantiate the strategy implementations of the given type from
   * {@value #STRATEGIES_LOCATION}, using the given class loader.
   * <p>The returned factories are sorted through {@link AnnotationAwareOrderComparator}.
   * <p> if duplicate implementation class names are
   * discovered for a given strategy type, only one instance of the duplicated
   * implementation type will be instantiated.
   * <p>For more advanced strategy loading with {@link ArgumentResolver} or
   * {@link FailureHandler} support use {@link #forDefaultResourceLocation(ClassLoader)}
   * to obtain a {@link InfraStrategies} instance.
   *
   * @param strategyType the interface or abstract class representing the strategy
   * @param classLoader the ClassLoader to use for loading (can be {@code null}
   * to use the default)
   * @throws IllegalArgumentException if any strategy implementation class cannot
   * be loaded or if an error occurs while instantiating any strategy
   */
  @Modifiable
  public static <T> List<T> find(Class<T> strategyType, @Nullable ClassLoader classLoader) {
    return forDefaultResourceLocation(classLoader).load(strategyType);
  }

  /**
   * Load and instantiate the strategy implementations of the given type from
   * {@value #STRATEGIES_LOCATION}, using the given class loader.
   * <p>The returned factories are sorted through {@link AnnotationAwareOrderComparator}.
   * <p> if duplicate implementation class names are
   * discovered for a given strategy type, only one instance of the duplicated
   * implementation type will be instantiated.
   * <p>For more advanced strategy loading with {@link ArgumentResolver} or
   * {@link FailureHandler} support use {@link #forDefaultResourceLocation(ClassLoader)}
   * to obtain a {@link InfraStrategies} instance.
   *
   * @param strategyType the interface or abstract class representing the strategy
   * @param classLoader the ClassLoader to use for loading (can be {@code null}
   * to use the default)
   * @throws IllegalArgumentException if any strategy implementation class cannot
   * be loaded or if an error occurs while instantiating any strategy
   */
  @Modifiable
  public static <T> List<T> find(Class<T> strategyType, @Nullable ClassLoader classLoader, ClassInstantiator instantiator) {
    return forDefaultResourceLocation(classLoader).load(strategyType, instantiator);
  }

  /**
   * Load and instantiate the strategy implementations of the given type from
   * {@value #STRATEGIES_LOCATION}, using the given class loader.
   * <p>The returned factories are sorted through {@link AnnotationAwareOrderComparator}.
   * <p> if duplicate implementation class names are
   * discovered for a given strategy type, only one instance of the duplicated
   * implementation type will be instantiated.
   * <p>For more advanced strategy loading with {@link ArgumentResolver} or
   * {@link FailureHandler} support use {@link #forDefaultResourceLocation(ClassLoader)}
   * to obtain a {@link InfraStrategies} instance.
   *
   * @param strategyType the interface or abstract class representing the strategy
   * @throws IllegalArgumentException if any strategy implementation class cannot
   * be loaded or if an error occurs while instantiating any strategy
   */
  @Modifiable
  public static <T> List<T> find(Class<T> strategyType, ClassInstantiator instantiator) {
    return forDefaultResourceLocation().load(strategyType, instantiator);
  }

  // names

  /**
   * Load the fully qualified class names of strategy implementations of the
   * given type from {@value #STRATEGIES_LOCATION}, using the given
   * class loader.
   * <p> if a particular implementation class name
   * is discovered more than once for the given strategy type, duplicates will
   * be ignored.
   *
   * @param strategyType the interface or abstract class representing the strategy
   * @throws IllegalArgumentException if an error occurs while loading strategy names
   * @see #findNames
   */
  @Unmodifiable
  public static List<String> findNames(Class<?> strategyType) {
    return findNames(strategyType, null);
  }

  /**
   * Load the fully qualified class names of strategy implementations of the
   * given type from {@value #STRATEGIES_LOCATION}, using the given
   * class loader.
   * <p> if a particular implementation class name
   * is discovered more than once for the given strategy type, duplicates will
   * be ignored.
   *
   * @param strategyType the interface or abstract class representing the strategy
   * @param classLoader the ClassLoader to use for loading resources; can be
   * {@code null} to use the default
   * @throws IllegalArgumentException if an error occurs while loading strategy names
   * @see #findNames
   */
  @Unmodifiable
  public static List<String> findNames(Class<?> strategyType, @Nullable ClassLoader classLoader) {
    return forDefaultResourceLocation(classLoader).getStrategyNames(strategyType);
  }

  /**
   * Load the fully qualified class names of strategy implementations of the
   * given type from {@value #STRATEGIES_LOCATION}, using the given
   * class loader.
   * <p> if a particular implementation class name
   * is discovered more than once for the given strategy type, duplicates will
   * be ignored.
   *
   * @param strategyKey the key representing the strategy
   * @throws IllegalArgumentException if an error occurs while loading strategy names
   * @see #findNames
   */
  @Unmodifiable
  public static List<String> findNames(String strategyKey) {
    return findNames(strategyKey, null);
  }

  /**
   * Load the fully qualified class names of strategy implementations of the
   * given type from {@value #STRATEGIES_LOCATION}, using the given
   * class loader.
   * <p> if a particular implementation class name
   * is discovered more than once for the given strategy type, duplicates will
   * be ignored.
   *
   * @param strategyKey the key representing the strategy
   * @param classLoader the ClassLoader to use for loading resources; can be
   * {@code null} to use the default
   * @throws IllegalArgumentException if an error occurs while loading strategy names
   * @see #findNames
   */
  @Unmodifiable
  public static List<String> findNames(String strategyKey, @Nullable ClassLoader classLoader) {
    return forDefaultResourceLocation(classLoader).getStrategyNames(strategyKey);
  }

  /**
   * Create a {@link InfraStrategies} instance that will load and
   * instantiate the strategy implementations from
   * {@value #STRATEGIES_LOCATION}, using the default class loader.
   *
   * @return a {@link InfraStrategies} instance
   * @see #forDefaultResourceLocation(ClassLoader)
   */
  public static InfraStrategies forDefaultResourceLocation() {
    return forDefaultResourceLocation(null);
  }

  /**
   * Create a {@link InfraStrategies} instance that will load and
   * instantiate the strategy implementations from
   * {@value #STRATEGIES_LOCATION}, using the given class loader.
   *
   * @param classLoader the ClassLoader to use for loading resources; can be
   * {@code null} to use the default
   * @return a {@link InfraStrategies} instance
   * @see #forDefaultResourceLocation()
   */
  public static InfraStrategies forDefaultResourceLocation(@Nullable ClassLoader classLoader) {
    return forResourceLocation(STRATEGIES_LOCATION, classLoader);
  }

  /**
   * Create a {@link InfraStrategies} instance that will load and
   * instantiate the strategy implementations from the given location, using
   * the default class loader.
   *
   * @param resourceLocation the resource location to look for factories
   * @return a {@link InfraStrategies} instance
   * @see #forResourceLocation(String, ClassLoader)
   */
  public static InfraStrategies forResourceLocation(String resourceLocation) {
    return forResourceLocation(resourceLocation, null);
  }

  /**
   * Create a {@link InfraStrategies} instance that will load and
   * instantiate the strategy implementations from the given location, using
   * the given class loader.
   *
   * @param resourceLocation the resource location to look for factories
   * @param classLoader the ClassLoader to use for loading resources; can be
   * {@code null} to use the default
   * @return a {@link InfraStrategies} instance
   * @see #forResourceLocation(String)
   */
  public static InfraStrategies forResourceLocation(String resourceLocation, @Nullable ClassLoader classLoader) {
    Assert.hasText(resourceLocation, "'resourceLocation' must not be empty");

    if (classLoader == null) {
      classLoader = InfraStrategies.class.getClassLoader();
    }

    Map<String, InfraStrategies> loaders = strategiesCache.get(classLoader);
    if (loaders == null) {
      synchronized(strategiesCache) {
        loaders = strategiesCache.get(classLoader);
        if (loaders == null) {
          loaders = new ConcurrentReferenceHashMap<>();
          strategiesCache.put(classLoader, loaders);
        }
      }
    }

    InfraStrategies strategies = loaders.get(resourceLocation);
    if (strategies == null) {
      synchronized(loaders) {
        strategies = loaders.get(resourceLocation);
        if (strategies == null) {
          strategies = new InfraStrategies(classLoader, loadResource(classLoader, resourceLocation));
          loaders.put(resourceLocation, strategies);
        }
      }
    }

    return strategies;
  }

  protected static Map<String, List<String>> loadResource(ClassLoader classLoader, String resourceLocation) {
    MultiValueMap<String, String> strategies = MultiValueMap.forLinkedHashMap();
    try {
      log.debug("Detecting strategies location '{}'", resourceLocation);
      Enumeration<URL> urls = classLoader.getResources(resourceLocation);
      while (urls.hasMoreElements()) {
        URL url = urls.nextElement();
        Properties properties = new Properties();

        try (InputStream inputStream = url.openStream()) {
          properties.load(inputStream);
        }

        log.debug("Reading strategies file '{}'", url);
        readStrategies(strategies, properties);
      }

      strategies.replaceAll(InfraStrategies::toDistinctUnmodifiableList);
    }
    catch (IOException ex) {
      throw new IllegalArgumentException(
              "Unable to load strategies from location [%s]".formatted(resourceLocation), ex);
    }
    return strategies.asReadOnly();
  }

  private static List<String> toDistinctUnmodifiableList(String strategyType, List<String> implementations) {
    return implementations.stream().distinct().toList();
  }

  /**
   * Internal instantiator used to create the strategy instance.
   */
  static final class DefaultInstantiator implements ClassInstantiator {

    private final @Nullable ArgumentResolver argumentResolver;

    DefaultInstantiator(@Nullable ArgumentResolver argumentResolver) {
      this.argumentResolver = argumentResolver;
    }

    /**
     * @param <T> the instance implementation type
     * @param implementation strategy implementation
     */
    @Override
    @SuppressWarnings("unchecked")
    public <T> T instantiate(Class<T> implementation) throws Exception {
      Constructor<?> constructor = findConstructor(implementation);
      if (constructor == null) {
        throw new IllegalStateException(
                "Class [%s] has no suitable constructor".formatted(implementation.getName()));
      }
      Class<?>[] types = constructor.getParameterTypes();
      @Nullable Object[] args = new Object[types.length];
      if (argumentResolver != null) {
        int i = 0;
        for (Class<?> type : types) {
          args[i++] = argumentResolver.resolve(type);
        }
      }
      ReflectionUtils.makeAccessible(constructor);
      return (T) constructor.newInstance(args);
    }

    private static @Nullable Constructor<?> findConstructor(Class<?> implementationClass) {
      // Same algorithm as BeanUtils.getResolvableConstructor
      Constructor<?> constructor = findSingleConstructor(implementationClass.getConstructors());
      if (constructor == null) {
        constructor = findSingleConstructor(implementationClass.getDeclaredConstructors());
        if (constructor == null) {
          constructor = findDeclaredConstructor(implementationClass);
        }
      }
      return constructor;
    }

    private static @Nullable Constructor<?> findSingleConstructor(Constructor<?>[] constructors) {
      return (constructors.length == 1 ? constructors[0] : null);
    }

    private static @Nullable Constructor<?> findDeclaredConstructor(Class<?> implementationClass) {
      try {
        return implementationClass.getDeclaredConstructor();
      }
      catch (NoSuchMethodException ex) {
        return null;
      }
    }

  }

  /**
   * Strategy for resolving constructor arguments based on their type.
   *
   * @see ArgumentResolver#of(Class, Object)
   * @see ArgumentResolver#ofSupplied(Class, Supplier)
   * @see ArgumentResolver#from(Function)
   */
  @FunctionalInterface
  public interface ArgumentResolver {

    /**
     * Resolve the given argument if possible.
     *
     * @param <T> the argument type
     * @param type the argument type
     * @return the resolved argument value or {@code null}
     */
    @Nullable
    <T> T resolve(Class<T> type);

    /**
     * Create a new composed {@link ArgumentResolver} by combining this resolver
     * with the given type and value.
     *
     * @param <T> the argument type
     * @param type the argument type
     * @param value the argument value
     * @return a new composite {@link ArgumentResolver} instance
     */
    default <T, V extends T> ArgumentResolver and(Class<T> type, V value) {
      return and(ArgumentResolver.of(type, value));
    }

    /**
     * Create a new composed {@link ArgumentResolver} by combining this resolver
     * with the given type and value.
     *
     * @param <T> the argument type
     * @param type the argument type
     * @param valueSupplier the argument value supplier
     * @return a new composite {@link ArgumentResolver} instance
     */
    default <T, V extends T> ArgumentResolver andSupplied(Class<T> type, Supplier<V> valueSupplier) {
      return and(ArgumentResolver.ofSupplied(type, valueSupplier));
    }

    /**
     * Create a new composed {@link ArgumentResolver} by combining this resolver
     * with the given resolver.
     *
     * @param next the argument resolver to add
     * @return a new composite {@link ArgumentResolver} instance
     */
    default ArgumentResolver and(ArgumentResolver next) {
      return from(type -> {
        Object resolved = resolve(type);
        return resolved != null ? resolved : next.resolve(type);
      });
    }

    /**
     * Factory method that returns an {@link ArgumentResolver} that always
     * returns {@code null}.
     *
     * @return a new {@link ArgumentResolver} instance
     */
    static ArgumentResolver none() {
      return from(type -> null);
    }

    /**
     * Factory method that can be used to create an {@link ArgumentResolver}
     * that resolves only the given type.
     *
     * @param <T> the argument type
     * @param type the argument type
     * @param value the argument value
     * @return a new {@link ArgumentResolver} instance
     */
    static <T, V extends T> ArgumentResolver of(Class<T> type, @Nullable V value) {
      return ofSupplied(type, always(value));
    }

    /**
     * Factory method that can be used to create an {@link ArgumentResolver}
     * that resolves only the given type.
     *
     * @param <T> the argument type
     * @param type the argument type
     * @param valueSupplier the argument value supplier
     * @return a new {@link ArgumentResolver} instance
     */
    static <T, V extends T> ArgumentResolver ofSupplied(Class<T> type, Supplier<@Nullable V> valueSupplier) {
      return from(candidateType -> candidateType.equals(type) ? valueSupplier.get() : null);
    }

    /**
     * Factory method that creates a new {@link ArgumentResolver} from a
     * lambda friendly function. The given function is provided with the
     * argument type and must provide an instance of that type or {@code null}.
     *
     * @param function the resolver function
     * @return a new {@link ArgumentResolver} instance backed by the function
     */
    static ArgumentResolver from(Function<Class<?>, @Nullable Object> function) {
      return new ArgumentResolver() {

        @SuppressWarnings("unchecked")
        @Override
        public <T> @Nullable T resolve(Class<T> type) {
          return (T) function.apply(type);
        }

      };
    }

  }

  /**
   * Strategy for handling a failure that occurs when instantiating a strategy.
   *
   * @see FailureHandler#throwing()
   * @see FailureHandler#logging(Logger)
   */
  @FunctionalInterface
  public interface FailureHandler {

    /**
     * Handle the {@code failure} that occurred when instantiating the
     * {@code strategyImplementationName} that was expected to be of the
     * given {@code strategyType}.
     *
     * @param strategyType the type of the strategy
     * @param strategyImplementationName the name of the strategy implementation
     * @param failure the failure that occurred
     * @see #throwing()
     * @see #logging
     */
    void handleFailure(Class<?> strategyType, String strategyImplementationName, Throwable failure);

    /**
     * Create a new {@link FailureHandler} that handles errors by throwing an
     * {@link IllegalArgumentException}.
     *
     * @return a new {@link FailureHandler} instance
     * @see #throwing(BiFunction)
     */
    static FailureHandler throwing() {
      return throwing(IllegalArgumentException::new);
    }

    /**
     * Create a new {@link FailureHandler} that handles errors by throwing an
     * exception.
     *
     * @param exceptionFactory strategy used to create the exception
     * @return a new {@link FailureHandler} instance
     */
    static FailureHandler throwing(BiFunction<String, Throwable, ? extends RuntimeException> exceptionFactory) {
      return handleMessage((messageSupplier, failure) -> {
        throw exceptionFactory.apply(messageSupplier.get(), failure);
      });
    }

    /**
     * Create a new {@link FailureHandler} that handles errors by logging trace
     * messages.
     *
     * @param logger the logger used to log messages
     * @return a new {@link FailureHandler} instance
     */
    static FailureHandler logging(Logger logger) {
      return handleMessage((messageSupplier, failure) ->
              logger.trace(LogMessage.from(messageSupplier), failure));
    }

    /**
     * Create a new {@link FailureHandler} that handles errors using a standard
     * formatted message.
     *
     * @param messageHandler the message handler used to handle the problem
     * @return a new {@link FailureHandler} instance
     */
    static FailureHandler handleMessage(BiConsumer<Supplier<String>, Throwable> messageHandler) {
      return (strategyType, implementationName, failure) -> {
        Supplier<String> messageSupplier = () -> "Unable to instantiate strategy class [%s] for strategy type [%s]"
                .formatted(implementationName, strategyType.getName());
        messageHandler.accept(messageSupplier, failure);
      };
    }

  }

}
