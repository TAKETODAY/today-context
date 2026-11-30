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

package infra.format.number.money;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Locale;

import javax.money.CurrencyUnit;
import javax.money.MonetaryAmount;
import javax.money.Monetary;
import javax.money.format.MonetaryFormats;

import infra.beans.PropertyValues;
import infra.core.i18n.LocaleContextHolder;
import infra.format.annotation.NumberFormat;
import infra.format.support.DefaultFormattingConversionService;
import infra.format.support.FormattingConversionService;
import infra.validation.DataBinder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mockStatic;

/**
 * @author Juergen Hoeller
 * @since 1.0
 */
public class MoneyFormattingTests {

  @Test
  void monetaryAmountFormatterUsesLocaleOrNamedFormat() {
    var amount = Monetary.getDefaultAmountFactory().setCurrency("USD").setNumber(12.5).create();
    var formatter = new MonetaryAmountFormatter();
    var localeFormat = MonetaryFormats.getAmountFormat(Locale.US);
    var text = formatter.print(amount, Locale.US);
    assertThat(text).isEqualTo(localeFormat.format(amount));
    assertThat(formatter.parse(text, Locale.US)).isEqualTo(localeFormat.parse(text));

    var named = new MonetaryAmountFormatter("default");
    formatter.setFormatName("default");
    try (var formats = mockStatic(MonetaryFormats.class)) {
      formats.when(() -> MonetaryFormats.getAmountFormat("default")).thenReturn(localeFormat);
      assertThat(named.print(amount, Locale.US)).isEqualTo(text);
      assertThat(formatter.print(amount, Locale.FRANCE)).isEqualTo(text);
    }
  }

  private final FormattingConversionService conversionService = new DefaultFormattingConversionService();

  @BeforeEach
  public void setUp() {
    LocaleContextHolder.setLocale(Locale.US);
  }

  @AfterEach
  public void tearDown() {
    LocaleContextHolder.setLocale(null);
  }

  @Test
  public void testAmountAndUnit() {
    MoneyHolder bean = new MoneyHolder();
    DataBinder binder = new DataBinder(bean);
    binder.setConversionService(conversionService);

    PropertyValues propertyValues = new PropertyValues();
    propertyValues.add("amount", "USD 10.50");
    propertyValues.add("unit", "USD");
    binder.bind(propertyValues);
    assertThat(binder.getBindingResult().getErrorCount()).isEqualTo(0);
    assertThat(binder.getBindingResult().getFieldValue("amount")).isEqualTo("USD10.50");
    assertThat(binder.getBindingResult().getFieldValue("unit")).isEqualTo("USD");
    assertThat(bean.getAmount().getNumber().doubleValue() == 10.5d).isTrue();
    assertThat(bean.getAmount().getCurrency().getCurrencyCode()).isEqualTo("USD");

    LocaleContextHolder.setLocale(Locale.CANADA);
    binder.bind(propertyValues);
    LocaleContextHolder.setLocale(Locale.US);
    assertThat(binder.getBindingResult().getErrorCount()).isEqualTo(0);
    assertThat(binder.getBindingResult().getFieldValue("amount")).isEqualTo("USD10.50");
    assertThat(binder.getBindingResult().getFieldValue("unit")).isEqualTo("USD");
    assertThat(bean.getAmount().getNumber().doubleValue() == 10.5d).isTrue();
    assertThat(bean.getAmount().getCurrency().getCurrencyCode()).isEqualTo("USD");
  }

  @Test
  public void testAmountWithNumberFormat1() {
    FormattedMoneyHolder1 bean = new FormattedMoneyHolder1();
    DataBinder binder = new DataBinder(bean);
    binder.setConversionService(conversionService);

    PropertyValues propertyValues = new PropertyValues();
    propertyValues.add("amount", "$10.50");
    binder.bind(propertyValues);
    assertThat(binder.getBindingResult().getErrorCount()).isEqualTo(0);
    assertThat(binder.getBindingResult().getFieldValue("amount")).isEqualTo("$10.50");
    assertThat(bean.getAmount().getNumber().doubleValue() == 10.5d).isTrue();
    assertThat(bean.getAmount().getCurrency().getCurrencyCode()).isEqualTo("USD");

    LocaleContextHolder.setLocale(Locale.CANADA);
    binder.bind(propertyValues);
    LocaleContextHolder.setLocale(Locale.US);
    assertThat(binder.getBindingResult().getErrorCount()).isEqualTo(0);
    assertThat(binder.getBindingResult().getFieldValue("amount")).isEqualTo("$10.50");
    assertThat(bean.getAmount().getNumber().doubleValue() == 10.5d).isTrue();
    assertThat(bean.getAmount().getCurrency().getCurrencyCode()).isEqualTo("CAD");
  }

  @Test
  public void testAmountWithNumberFormat2() {
    FormattedMoneyHolder2 bean = new FormattedMoneyHolder2();
    DataBinder binder = new DataBinder(bean);
    binder.setConversionService(conversionService);

    PropertyValues propertyValues = new PropertyValues();
    propertyValues.add("amount", "10.50");
    binder.bind(propertyValues);
    assertThat(binder.getBindingResult().getErrorCount()).isEqualTo(0);
    assertThat(binder.getBindingResult().getFieldValue("amount")).isEqualTo("10.5");
    assertThat(bean.getAmount().getNumber().doubleValue() == 10.5d).isTrue();
    assertThat(bean.getAmount().getCurrency().getCurrencyCode()).isEqualTo("USD");
  }

  @Test
  public void testAmountWithNumberFormat3() {
    FormattedMoneyHolder3 bean = new FormattedMoneyHolder3();
    DataBinder binder = new DataBinder(bean);
    binder.setConversionService(conversionService);

    PropertyValues propertyValues = new PropertyValues();
    propertyValues.add("amount", "10%");
    binder.bind(propertyValues);
    assertThat(binder.getBindingResult().getErrorCount()).isEqualTo(0);
    assertThat(binder.getBindingResult().getFieldValue("amount")).isEqualTo("10%");
    assertThat(bean.getAmount().getNumber().doubleValue() == 0.1d).isTrue();
    assertThat(bean.getAmount().getCurrency().getCurrencyCode()).isEqualTo("USD");
  }

  @Test
  public void testAmountWithNumberFormat4() {
    FormattedMoneyHolder4 bean = new FormattedMoneyHolder4();
    DataBinder binder = new DataBinder(bean);
    binder.setConversionService(conversionService);

    PropertyValues propertyValues = new PropertyValues();
    propertyValues.add("amount", "010.500");
    binder.bind(propertyValues);
    assertThat(binder.getBindingResult().getErrorCount()).isEqualTo(0);
    assertThat(binder.getBindingResult().getFieldValue("amount")).isEqualTo("010.500");
    assertThat(bean.getAmount().getNumber().doubleValue() == 10.5d).isTrue();
    assertThat(bean.getAmount().getCurrency().getCurrencyCode()).isEqualTo("USD");
  }

  @Test
  public void testAmountWithNumberFormat5() {
    FormattedMoneyHolder5 bean = new FormattedMoneyHolder5();
    DataBinder binder = new DataBinder(bean);
    binder.setConversionService(conversionService);

    PropertyValues propertyValues = new PropertyValues();
    propertyValues.add("amount", "USD 10.50");
    binder.bind(propertyValues);
    assertThat(binder.getBindingResult().getErrorCount()).isEqualTo(0);
    assertThat(binder.getBindingResult().getFieldValue("amount")).isEqualTo("USD 010.500");
    assertThat(bean.getAmount().getNumber().doubleValue() == 10.5d).isTrue();
    assertThat(bean.getAmount().getCurrency().getCurrencyCode()).isEqualTo("USD");

    LocaleContextHolder.setLocale(Locale.CANADA);
    binder.bind(propertyValues);
    LocaleContextHolder.setLocale(Locale.US);
    assertThat(binder.getBindingResult().getErrorCount()).isEqualTo(0);
    assertThat(binder.getBindingResult().getFieldValue("amount")).isEqualTo("USD 010.500");
    assertThat(bean.getAmount().getNumber().doubleValue() == 10.5d).isTrue();
    assertThat(bean.getAmount().getCurrency().getCurrencyCode()).isEqualTo("USD");
  }

  public static class MoneyHolder {

    private MonetaryAmount amount;

    private CurrencyUnit unit;

    public MonetaryAmount getAmount() {
      return amount;
    }

    public void setAmount(MonetaryAmount amount) {
      this.amount = amount;
    }

    public CurrencyUnit getUnit() {
      return unit;
    }

    public void setUnit(CurrencyUnit unit) {
      this.unit = unit;
    }
  }

  public static class FormattedMoneyHolder1 {

    @NumberFormat
    private MonetaryAmount amount;

    public MonetaryAmount getAmount() {
      return amount;
    }

    public void setAmount(MonetaryAmount amount) {
      this.amount = amount;
    }
  }

  public static class FormattedMoneyHolder2 {

    @NumberFormat(style = NumberFormat.Style.NUMBER)
    private MonetaryAmount amount;

    public MonetaryAmount getAmount() {
      return amount;
    }

    public void setAmount(MonetaryAmount amount) {
      this.amount = amount;
    }
  }

  public static class FormattedMoneyHolder3 {

    @NumberFormat(style = NumberFormat.Style.PERCENT)
    private MonetaryAmount amount;

    public MonetaryAmount getAmount() {
      return amount;
    }

    public void setAmount(MonetaryAmount amount) {
      this.amount = amount;
    }
  }

  public static class FormattedMoneyHolder4 {

    @NumberFormat(pattern = "#000.000#")
    private MonetaryAmount amount;

    public MonetaryAmount getAmount() {
      return amount;
    }

    public void setAmount(MonetaryAmount amount) {
      this.amount = amount;
    }
  }

  public static class FormattedMoneyHolder5 {

    @NumberFormat(pattern = "\u00A4\u00A4 #000.000#")
    private MonetaryAmount amount;

    public MonetaryAmount getAmount() {
      return amount;
    }

    public void setAmount(MonetaryAmount amount) {
      this.amount = amount;
    }
  }

}
