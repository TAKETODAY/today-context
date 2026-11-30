package infra.persistence.config;

import infra.persistence.support.DefaultEntityManager;

/**
 * Customizer for {@link DefaultEntityManager}.
 *
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
public interface EntityManagerCustomizer {

  /**
   * Customize the given {@link DefaultEntityManager}.
   *
   * @param manager the default entity manager to customize
   */
  void customize(DefaultEntityManager manager);

}
