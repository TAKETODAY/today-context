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

package infra.mail;

import org.jspecify.annotations.Nullable;

import java.io.Serializable;
import java.util.Date;

import infra.util.Assert;
import infra.mail.javamail.JavaMailSender;
import infra.mail.javamail.MimeMailMessage;
import infra.mail.javamail.MimeMessageHelper;
import infra.mail.javamail.MimeMessagePreparator;
import infra.util.ObjectUtils;
import infra.util.StringUtils;

/**
 * Models a simple mail message, including data such as the from, to, cc, subject,
 * and text fields.
 *
 * <p>Consider {@code JavaMailSender} and JavaMail {@code MimeMessages} for creating
 * more sophisticated messages, for example messages with attachments, special
 * character encodings, or personal names that accompany mail addresses.
 *
 * @author Dmitriy Kopylenko
 * @author Juergen Hoeller
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @see MailSender
 * @see JavaMailSender
 * @see MimeMessagePreparator
 * @see MimeMessageHelper
 * @see MimeMailMessage
 * @since 1.0
 */
@SuppressWarnings("serial")
public class SimpleMailMessage implements MailMessage, Serializable {

  @Nullable
  private String from;

  @Nullable
  private String replyTo;

  private String @Nullable [] to;

  private String @Nullable [] cc;

  private String @Nullable [] bcc;

  @Nullable
  private Date sentDate;

  @Nullable
  private String subject;

  @Nullable
  private String text;

  /**
   * Create a new {@code SimpleMailMessage}.
   */
  public SimpleMailMessage() {
  }

  /**
   * Copy constructor for creating a new {@code SimpleMailMessage} from the state
   * of an existing {@code SimpleMailMessage} instance.
   */
  public SimpleMailMessage(SimpleMailMessage original) {
    Assert.notNull(original, "'original' message argument is required");
    this.from = original.getFrom();
    this.replyTo = original.getReplyTo();
    this.to = copyOrNull(original.getTo());
    this.cc = copyOrNull(original.getCc());
    this.bcc = copyOrNull(original.getBcc());
    this.sentDate = copyOrNull(original.sentDate);
    this.subject = original.getSubject();
    this.text = original.getText();
  }

  @Override
  public void setFrom(String from) {
    this.from = from;
  }

  @Nullable
  public String getFrom() {
    return this.from;
  }

  @Override
  public void setReplyTo(String replyTo) {
    this.replyTo = replyTo;
  }

  @Nullable
  public String getReplyTo() {
    return this.replyTo;
  }

  @Override
  public void setTo(String to) {
    this.to = new String[] { to };
  }

  @Override
  public void setTo(String... to) {
    this.to = to;
  }

  public String @Nullable [] getTo() {
    return this.to;
  }

  @Override
  public void setCc(String cc) {
    this.cc = new String[] { cc };
  }

  @Override
  public void setCc(String... cc) {
    this.cc = cc;
  }

  public String @Nullable [] getCc() {
    return this.cc;
  }

  @Override
  public void setBcc(String bcc) {
    this.bcc = new String[] { bcc };
  }

  @Override
  public void setBcc(String... bcc) {
    this.bcc = bcc;
  }

  public String @Nullable [] getBcc() {
    return this.bcc;
  }

  @Override
  public void setSentDate(Date sentDate) {
    this.sentDate = copyOrNull(sentDate);
  }

  @Nullable
  public Date getSentDate() {
    return copyOrNull(this.sentDate);
  }

  @Override
  public void setSubject(String subject) {
    this.subject = subject;
  }

  @Nullable
  public String getSubject() {
    return this.subject;
  }

  @Override
  public void setText(String text) {
    this.text = text;
  }

  @Nullable
  public String getText() {
    return this.text;
  }

  /**
   * Copy the contents of this message to the given target message.
   *
   * @param target the {@code MailMessage} to copy to
   */
  public void copyTo(MailMessage target) {
    Assert.notNull(target, "'target' MailMessage is required");
    if (getFrom() != null) {
      target.setFrom(getFrom());
    }
    if (getReplyTo() != null) {
      target.setReplyTo(getReplyTo());
    }
    if (getTo() != null) {
      target.setTo(copy(getTo()));
    }
    if (getCc() != null) {
      target.setCc(copy(getCc()));
    }
    if (getBcc() != null) {
      target.setBcc(copy(getBcc()));
    }
    if (this.sentDate != null) {
      target.setSentDate((Date) this.sentDate.clone());
    }
    if (getSubject() != null) {
      target.setSubject(getSubject());
    }
    if (getText() != null) {
      target.setText(getText());
    }
  }

  @Override
  public boolean equals(@Nullable Object other) {
    if (this == other) {
      return true;
    }
    if (!(other instanceof SimpleMailMessage otherMessage)) {
      return false;
    }
    return (ObjectUtils.nullSafeEquals(this.from, otherMessage.from) &&
            ObjectUtils.nullSafeEquals(this.replyTo, otherMessage.replyTo) &&
            ObjectUtils.nullSafeEquals(this.to, otherMessage.to) &&
            ObjectUtils.nullSafeEquals(this.cc, otherMessage.cc) &&
            ObjectUtils.nullSafeEquals(this.bcc, otherMessage.bcc) &&
            ObjectUtils.nullSafeEquals(this.sentDate, otherMessage.sentDate) &&
            ObjectUtils.nullSafeEquals(this.subject, otherMessage.subject) &&
            ObjectUtils.nullSafeEquals(this.text, otherMessage.text));
  }

  @Override
  public int hashCode() {
    return ObjectUtils.nullSafeHash(this.from, this.replyTo, this.to, this.cc,
            this.bcc, this.sentDate, this.subject);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder("SimpleMailMessage: ");
    sb.append("from=").append(this.from).append("; ");
    sb.append("replyTo=").append(this.replyTo).append("; ");
    sb.append("to=").append(StringUtils.arrayToCommaDelimitedString(this.to)).append("; ");
    sb.append("cc=").append(StringUtils.arrayToCommaDelimitedString(this.cc)).append("; ");
    sb.append("bcc=").append(StringUtils.arrayToCommaDelimitedString(this.bcc)).append("; ");
    sb.append("sentDate=").append(this.sentDate).append("; ");
    sb.append("subject=").append(this.subject).append("; ");
    sb.append("text=").append(this.text);
    return sb.toString();
  }

  private static String @Nullable [] copyOrNull(String @Nullable [] state) {
    if (state == null) {
      return null;
    }
    return copy(state);
  }

  private static @Nullable Date copyOrNull(@Nullable Date date) {
    return (date != null ? (Date) date.clone() : null);
  }

  private static String[] copy(String[] state) {
    return state.clone();
  }

}
