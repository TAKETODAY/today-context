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

package infra.app.context.config;

import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

import infra.context.properties.bind.BindResult;
import infra.context.properties.bind.Bindable;
import infra.context.properties.bind.Binder;
import infra.context.properties.source.ConfigurationPropertyName;
import infra.core.ResolvableType;
import infra.core.env.Environment;
import infra.core.style.ToStringBuilder;
import infra.util.CollectionUtils;
import infra.util.LinkedMultiValueMap;
import infra.util.MultiValueMap;
import infra.util.StringUtils;

/**
 * Provides access to environment profiles that have either been set directly on the
 * {@link Environment} or will be set based on configuration data property values.
 *
 * @author Phillip Webb
 * @author Madhura Bhave
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class Profiles implements Iterable<String> {

  /**
   * Name of property to set to specify additionally included active profiles.
   */
  public static final String INCLUDE_PROFILES_PROPERTY_NAME = "infra.profiles.include";

  static final ConfigurationPropertyName INCLUDE_PROFILES = ConfigurationPropertyName.of(
          Profiles.INCLUDE_PROFILES_PROPERTY_NAME);

  private static final Bindable<MultiValueMap<String, String>> STRING_STRINGS_MAP = Bindable.of(
          ResolvableType.forClassWithGenerics(MultiValueMap.class, String.class, String.class));

  private static final Bindable<Set<String>> STRING_SET = Bindable.setOf(String.class);

  private final MultiValueMap<String, String> groups;

  private final List<String> activeProfiles;

  private final List<String> defaultProfiles;

  /**
   * Create a new {@link Profiles} instance based on the {@link Environment} and
   * {@link Binder}.
   *
   * @param environment the source environment
   * @param binder the binder for profile properties
   * @param additionalProfiles any additional active profiles
   */
  Profiles(Environment environment, Binder binder, @Nullable Collection<String> additionalProfiles) {
    ProfilesValidator validator = ProfilesValidator.get(binder);
    if (additionalProfiles != null) {
      validator.validate(additionalProfiles, () -> "Invalid profile property value found in additional profiles");
    }
    this.groups = binder.bind("infra.profiles.group", STRING_STRINGS_MAP, validator).orElseGet(LinkedMultiValueMap::new);
    this.activeProfiles = expandProfiles(getActivatedProfiles(environment, binder, validator, additionalProfiles));
    this.defaultProfiles = expandProfiles(getDefaultProfiles(environment, binder, validator));
  }

  private List<String> getActivatedProfiles(Environment environment, Binder binder, ProfilesValidator validator,
          @Nullable Collection<String> additionalProfiles) {
    return asUniqueItemList(getProfiles(environment, binder, validator, Type.ACTIVE), additionalProfiles);
  }

  private List<String> getDefaultProfiles(Environment environment, Binder binder, ProfilesValidator validator) {
    return asUniqueItemList(getProfiles(environment, binder, validator, Type.DEFAULT));
  }

  @SuppressWarnings("NullAway")
  private Collection<String> getProfiles(Environment environment, Binder binder, ProfilesValidator validator, Type type) {
    String environmentPropertyValue = environment.getProperty(type.name);
    Set<String> environmentPropertyProfiles
            = StringUtils.isEmpty(environmentPropertyValue)
            ? Collections.emptySet()
            : StringUtils.commaDelimitedListToSet(StringUtils.trimAllWhitespace(environmentPropertyValue));

    validator.validate(environmentPropertyProfiles,
            () -> "Invalid profile property value found in Environment under '%s'".formatted(type.name));
    LinkedHashSet<String> environmentProfiles = new LinkedHashSet<>(Arrays.asList(type.get(environment)));
    BindResult<Set<String>> boundProfiles = binder.bind(type.name, STRING_SET, validator);
    if (hasProgrammaticallySetProfiles(type,
            environmentPropertyValue, environmentPropertyProfiles, environmentProfiles)) {
      if (!type.mergeWithEnvironmentProfiles || !boundProfiles.isBound()) {
        return environmentProfiles;
      }
      return boundProfiles.map(bound -> merge(environmentProfiles, bound)).get();
    }
    return boundProfiles.orElse(type.defaultValue);
  }

  private boolean hasProgrammaticallySetProfiles(Type type, @Nullable String environmentPropertyValue,
          Set<String> environmentPropertyProfiles, Set<String> environmentProfiles) {
    if (StringUtils.isEmpty(environmentPropertyValue)) {
      return !type.defaultValue.equals(environmentProfiles);
    }
    if (type.defaultValue.equals(environmentProfiles)) {
      return false;
    }
    return !environmentPropertyProfiles.equals(environmentProfiles);
  }

  private Set<String> merge(Set<String> environmentProfiles, Set<String> bound) {
    Set<String> result = new LinkedHashSet<>(environmentProfiles);
    result.addAll(bound);
    return result;
  }

  private List<String> expandProfiles(List<String> profiles) {
    ArrayDeque<String> stack = new ArrayDeque<>();
    for (String profile : asReversedList(profiles)) {
      stack.push(profile);
    }
    LinkedHashSet<String> expandedProfiles = new LinkedHashSet<>();
    while (!stack.isEmpty()) {
      String current = stack.pop();
      if (expandedProfiles.add(current)) {
        asReversedList(this.groups.get(current)).forEach(stack::push);
      }
    }
    return asUniqueItemList(expandedProfiles);
  }

  private List<String> asReversedList(@Nullable List<String> list) {
    if (CollectionUtils.isEmpty(list)) {
      return Collections.emptyList();
    }
    ArrayList<String> reversed = new ArrayList<>(list);
    Collections.reverse(reversed);
    return reversed;
  }

  private List<String> asUniqueItemList(Collection<String> profiles) {
    return asUniqueItemList(profiles, null);
  }

  private List<String> asUniqueItemList(Collection<String> profiles, @Nullable Collection<String> additional) {
    LinkedHashSet<String> uniqueItems = new LinkedHashSet<>();
    if (CollectionUtils.isNotEmpty(additional)) {
      uniqueItems.addAll(additional);
    }
    uniqueItems.addAll(profiles);
    return List.copyOf(uniqueItems);
  }

  /**
   * Return an iterator for all {@link #getAccepted() accepted profiles}.
   */
  @Override
  public Iterator<String> iterator() {
    return getAccepted().iterator();
  }

  /**
   * Return the active profiles.
   *
   * @return the active profiles
   */
  public List<String> getActive() {
    return this.activeProfiles;
  }

  /**
   * Return the default profiles.
   *
   * @return the active profiles
   */
  public List<String> getDefault() {
    return this.defaultProfiles;
  }

  /**
   * Return the accepted profiles.
   *
   * @return the accepted profiles
   */
  public List<String> getAccepted() {
    return (!this.activeProfiles.isEmpty()) ? this.activeProfiles : this.defaultProfiles;
  }

  /**
   * Return if the given profile is active.
   *
   * @param profile the profile to test
   * @return if the profile is active
   */
  public boolean isAccepted(String profile) {
    return getAccepted().contains(profile);
  }

  @Override
  public String toString() {
    ToStringBuilder creator = new ToStringBuilder(this);
    creator.append("active", getActive().toString());
    creator.append("default", getDefault().toString());
    creator.append("accepted", getAccepted().toString());
    return creator.toString();
  }

  /**
   * A profiles type that can be obtained.
   */
  private enum Type {

    ACTIVE(Environment.KEY_ACTIVE_PROFILES,
            Environment::getActiveProfiles, true,
            Collections.emptySet()),

    DEFAULT(Environment.KEY_DEFAULT_PROFILES,
            Environment::getDefaultProfiles, false,
            Collections.singleton(Environment.DEFAULT_PROFILE));

    public final String name;
    public final Set<String> defaultValue;
    public final boolean mergeWithEnvironmentProfiles;

    private final Function<Environment, String[]> getter;

    Type(String name, Function<Environment, String[]> getter,
            boolean mergeWithEnvironmentProfiles, Set<String> defaultValue) {
      this.name = name;
      this.getter = getter;
      this.defaultValue = defaultValue;
      this.mergeWithEnvironmentProfiles = mergeWithEnvironmentProfiles;
    }

    public String[] get(Environment environment) {
      return this.getter.apply(environment);
    }

  }

}
