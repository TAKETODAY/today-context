package infra.jdbc.config;

import infra.jdbc.type.TypeHandlerManager;

/**
 * Customizer for {@link TypeHandlerManager}.
 *
 * @author <a href="https://github.com/TAKETODAY">TAKETODAY</a>
 * @since 1.0
 */
public interface TypeHandlerManagerCustomizer {

  /**
   * Customize the given {@link TypeHandlerManager}.
   *
   * @param manager the type handler manager to customize
   */
  void customize(TypeHandlerManager manager);

}
