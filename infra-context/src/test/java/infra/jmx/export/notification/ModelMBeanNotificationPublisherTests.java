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

package infra.jmx.export.notification;

import org.junit.jupiter.api.Test;

import javax.management.AttributeChangeNotification;
import javax.management.MBeanException;
import javax.management.MalformedObjectNameException;
import javax.management.Notification;
import javax.management.ObjectName;
import javax.management.RuntimeOperationsException;
import javax.management.modelmbean.ModelMBeanNotificationBroadcaster;

import infra.jmx.export.InfraModelMBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;

/**
 * @author Rick Evans
 * @author Chris Beams
 */
public class ModelMBeanNotificationPublisherTests {

  @Test
  void notificationFailureCanReportARejectedNotificationWithoutAnUnderlyingCause() {
    assertThat(new UnableToSendNotificationException("Notification rejected"))
            .hasMessage("Notification rejected").hasNoCause();
  }

  @Test
  public void testCtorWithNullMBean() throws Exception {
    assertThatIllegalArgumentException().isThrownBy(() ->
            new ModelMBeanNotificationPublisher(null, createObjectName(), this));
  }

  @Test
  public void testCtorWithNullObjectName() throws Exception {
    assertThatIllegalArgumentException().isThrownBy(() ->
            new ModelMBeanNotificationPublisher(new InfraModelMBean(), null, this));
  }

  @Test
  public void testCtorWithNullManagedResource() throws Exception {
    assertThatIllegalArgumentException().isThrownBy(() ->
            new ModelMBeanNotificationPublisher(new InfraModelMBean(), createObjectName(), null));
  }

  @Test
  public void testSendNullNotification() throws Exception {
    NotificationPublisher publisher
            = new ModelMBeanNotificationPublisher(new InfraModelMBean(), createObjectName(), this);
    assertThatIllegalArgumentException().isThrownBy(() ->
            publisher.sendNotification(null));
  }

  @Test
  public void testSendVanillaNotification() throws Exception {
    StubInfraModelMBean mbean = new StubInfraModelMBean();
    Notification notification = new Notification("network.alarm.router", mbean, 1872);
    ObjectName objectName = createObjectName();

    NotificationPublisher publisher = new ModelMBeanNotificationPublisher(mbean, objectName, mbean);
    publisher.sendNotification(notification);

    assertThat(mbean.getActualNotification()).isNotNull();
    assertThat(mbean.getActualNotification()).as("The exact same Notification is not being passed through from the publisher to the mbean.").isSameAs(notification);
    assertThat(mbean.getActualNotification().getSource()).as("The 'source' property of the Notification is not being set to the ObjectName of the associated MBean.").isSameAs(objectName);
  }

  @Test
  public void testSendAttributeChangeNotification() throws Exception {
    StubInfraModelMBean mbean = new StubInfraModelMBean();
    Notification notification = new AttributeChangeNotification(mbean, 1872, System.currentTimeMillis(), "Shall we break for some tea?", "agree", "java.lang.Boolean", Boolean.FALSE, Boolean.TRUE);
    ObjectName objectName = createObjectName();

    NotificationPublisher publisher = new ModelMBeanNotificationPublisher(mbean, objectName, mbean);
    publisher.sendNotification(notification);

    assertThat(mbean.getActualNotification()).isNotNull();
    boolean condition = mbean.getActualNotification() instanceof AttributeChangeNotification;
    assertThat(condition).isTrue();
    assertThat(mbean.getActualNotification()).as("The exact same Notification is not being passed through from the publisher to the mbean.").isSameAs(notification);
    assertThat(mbean.getActualNotification().getSource()).as("The 'source' property of the Notification is not being set to the ObjectName of the associated MBean.").isSameAs(objectName);
  }

  @Test
  public void testSendAttributeChangeNotificationWhereSourceIsNotTheManagedResource() throws Exception {
    StubInfraModelMBean mbean = new StubInfraModelMBean();
    Notification notification = new AttributeChangeNotification(this, 1872, System.currentTimeMillis(), "Shall we break for some tea?", "agree", "java.lang.Boolean", Boolean.FALSE, Boolean.TRUE);
    ObjectName objectName = createObjectName();

    NotificationPublisher publisher = new ModelMBeanNotificationPublisher(mbean, objectName, mbean);
    publisher.sendNotification(notification);

    assertThat(mbean.getActualNotification()).isNotNull();
    boolean condition = mbean.getActualNotification() instanceof AttributeChangeNotification;
    assertThat(condition).isTrue();
    assertThat(mbean.getActualNotification()).as("The exact same Notification is not being passed through from the publisher to the mbean.").isSameAs(notification);
    assertThat(mbean.getActualNotification().getSource()).as("The 'source' property of the Notification is *wrongly* being set to the ObjectName of the associated MBean.").isSameAs(this);
  }

  private static ObjectName createObjectName() throws MalformedObjectNameException {
    return ObjectName.getInstance("foo:type=bar");
  }

  @Test
  void replacesNullSourceAndReportsBroadcasterFailure() throws Exception {
    ModelMBeanNotificationBroadcaster broadcaster = mock(ModelMBeanNotificationBroadcaster.class);
    ObjectName name = createObjectName();
    Notification notification = new Notification("infra.change", this, 1);
    notification.setSource(null);
    MBeanException failure = new MBeanException(new IllegalStateException("delivery failed"));
    willThrow(failure).given(broadcaster).sendNotification(notification);
    NotificationPublisher publisher = new ModelMBeanNotificationPublisher(broadcaster, name, this);

    assertThatExceptionOfType(UnableToSendNotificationException.class).isThrownBy(() -> publisher.sendNotification(notification))
            .withMessageContaining("Unable to send notification").withCause(failure);
    assertThat(notification.getSource()).isEqualTo(name);
  }

  private static class StubInfraModelMBean extends InfraModelMBean {

    private Notification actualNotification;

    public StubInfraModelMBean() throws MBeanException, RuntimeOperationsException {
    }

    public Notification getActualNotification() {
      return this.actualNotification;
    }

    @Override
    public void sendNotification(Notification notification) throws RuntimeOperationsException {
      this.actualNotification = notification;
    }

    @Override
    public void sendAttributeChangeNotification(AttributeChangeNotification notification) throws RuntimeOperationsException {
      this.actualNotification = notification;
    }
  }

}
