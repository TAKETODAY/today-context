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

package infra.web.mock;

import org.jspecify.annotations.Nullable;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringReader;
import java.io.UnsupportedEncodingException;
import java.security.Principal;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.stream.Collectors;

import infra.context.ApplicationContext;
import infra.core.DefaultAttributeAccessor;
import infra.http.HttpHeaders;
import infra.http.MediaType;
import infra.lang.Constant;
import infra.lang.Contract;
import infra.session.Session;
import infra.util.Assert;
import infra.util.LinkedCaseInsensitiveMap;
import infra.util.LinkedMultiValueMap;
import infra.util.MultiValueMap;
import infra.util.ObjectUtils;
import infra.util.StringUtils;
import infra.web.mock.api.Cookie;
import infra.web.mock.api.MockContext;
import infra.web.mock.api.MockDispatchType;
import infra.web.mock.api.MockException;
import infra.web.mock.api.MockInputStream;
import infra.web.multipart.Part;

/**
 * Mock implementation of the {@link MockRequest} interface.
 *
 * <p>The default, preferred {@link Locale} for the <em>server</em> mocked by this request
 * is {@link Locale#ENGLISH}. This value can be changed via {@link #addPreferredLocale}
 * or {@link #setPreferredLocales}.
 *
 * @author Juergen Hoeller
 * @author Rod Johnson
 * @author Rick Evans
 * @author Mark Fisher
 * @author Chris Beams
 * @author Sam Brannen
 * @author Brian Clozel
 * @since 4.0
 */
public class MockRequest extends DefaultAttributeAccessor {

  private static final String HTTP = "http";

  private static final String HTTPS = "https";

  private static final String CHARSET_PREFIX = "charset=";

  private static final TimeZone GMT = TimeZone.getTimeZone("GMT");

  private static final BufferedReader EMPTY_BUFFERED_READER =
          new BufferedReader(new StringReader(""));

  /**
   * Date formats as specified in the HTTP RFC.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7231#section-7.1.1.1">Section 7.1.1.1 of RFC 7231</a>
   */
  private static final String[] DATE_FORMATS = new String[] {
          "EEE, dd MMM yyyy HH:mm:ss zzz",
          "EEE, dd-MMM-yy HH:mm:ss zzz",
          "EEE MMM dd HH:mm:ss yyyy"
  };

  // ---------------------------------------------------------------------
  // Public constants
  // ---------------------------------------------------------------------

  /**
   * The default protocol: 'HTTP/1.1'.
   */
  public static final String DEFAULT_PROTOCOL = "HTTP/1.1";

  /**
   * The default scheme: 'http'.
   */
  public static final String DEFAULT_SCHEME = HTTP;

  /**
   * The default server address: '127.0.0.1'.
   */
  public static final String DEFAULT_SERVER_ADDR = "127.0.0.1";

  /**
   * The default server name: 'localhost'.
   */
  public static final String DEFAULT_SERVER_NAME = Constant.LOCALHOST;

  /**
   * The default server port: '80'.
   */
  public static final int DEFAULT_SERVER_PORT = 80;

  /**
   * The default remote address: '127.0.0.1'.
   */
  public static final String DEFAULT_REMOTE_ADDR = "127.0.0.1";

  /**
   * The default remote host: 'localhost'.
   */
  public static final String DEFAULT_REMOTE_HOST = Constant.LOCALHOST;

  // ---------------------------------------------------------------------
  // Lifecycle properties
  // ---------------------------------------------------------------------

  private boolean active = true;

  // ---------------------------------------------------------------------
  // MockRequest properties
  // ---------------------------------------------------------------------

  private @Nullable String characterEncoding;

  private byte @Nullable [] content;

  private @Nullable String contentType;

  private @Nullable MockInputStream inputStream;

  private @Nullable BufferedReader reader;

  private final Map<String, String[]> parameters = new LinkedHashMap<>(16);

  private String protocol = DEFAULT_PROTOCOL;

  private String scheme = DEFAULT_SCHEME;

  private String serverName = DEFAULT_SERVER_NAME;

  private int serverPort = DEFAULT_SERVER_PORT;

  private String remoteAddr = DEFAULT_REMOTE_ADDR;

  private String remoteHost = DEFAULT_REMOTE_HOST;

  /** List of locales in descending order. */
  private final LinkedList<Locale> locales = new LinkedList<>();

  private boolean secure = false;

  private int remotePort = DEFAULT_SERVER_PORT;

  private String localName = DEFAULT_SERVER_NAME;

  private String localAddr = DEFAULT_SERVER_ADDR;

  private int localPort = DEFAULT_SERVER_PORT;

  private volatile boolean asyncStarted = false;

  private boolean asyncSupported = false;

  private volatile @Nullable MockAsyncContext asyncContext;

  private MockDispatchType dispatchType = MockDispatchType.INITIAL;

  // ---------------------------------------------------------------------
  // MockRequest properties
  // ---------------------------------------------------------------------

  private @Nullable String authType;

  private Cookie @Nullable [] cookies;

  private final Map<String, HeaderValueHolder> headers = new LinkedCaseInsensitiveMap<>();

  private @Nullable String method;

  private @Nullable String queryString;

  private @Nullable Principal userPrincipal;

  private final Set<String> userRoles = new LinkedHashSet<>();

  private @Nullable String requestedSessionId;

  private @Nullable String requestURI;

  private @Nullable String uriTemplate;

  private @Nullable Session session;

  private @Nullable Boolean requestedSessionIdValid;

  private boolean requestedSessionIdFromCookie = true;

  private boolean requestedSessionIdFromURL = false;

  protected final MultiValueMap<String, Part> parts = new LinkedMultiValueMap<>();

  private @Nullable ApplicationContext applicationContext;

  // ---------------------------------------------------------------------
  // Constructors
  // ---------------------------------------------------------------------

  /**
   * Create a new {@code MockRequest} with a default
   * {@link DefaultMockContext}.
   *
   * @see #MockRequest(String, String)
   */
  public MockRequest() {
    this("GET", "");
  }

  /**
   * Create a new {@code MockRequest} with the supplied {@link MockContext},
   * {@code method}, and {@code requestURI}.
   * <p>The preferred locale will be set to {@link Locale#ENGLISH}.
   *
   * @param method the request method (may be {@code null})
   * @param requestURI the request URI (may be {@code null})
   * @see #setMethod
   * @see #setRequestURI
   * @see #setPreferredLocales
   * @see DefaultMockContext
   */
  public MockRequest(@Nullable String method, @Nullable String requestURI) {
    this.method = method;
    this.requestURI = requestURI;
    this.locales.add(Locale.ENGLISH);
  }

  // ---------------------------------------------------------------------
  // Lifecycle methods
  // ---------------------------------------------------------------------

  /**
   * Return whether this request is still active (that is, not completed yet).
   */
  public boolean isActive() {
    return this.active;
  }

  /**
   * Mark this request as completed, keeping its state.
   */
  public void close() {
    this.active = false;
  }

  /**
   * Invalidate this request, clearing its state.
   */
  public void invalidate() {
    close();
    clearAttributes();
  }

  /**
   * Check whether this request is still active (that is, not completed yet),
   * throwing an IllegalStateException if not active anymore.
   */
  protected void checkActive() throws IllegalStateException {
    Assert.state(this.active, "Request is not active anymore");
  }

  // ---------------------------------------------------------------------
  // MockRequest interface
  // ---------------------------------------------------------------------

  public @Nullable Object getAttribute(String name) {
    checkActive();
    return super.getAttribute(name);
  }

  public String[] getAttributeNames() {
    checkActive();
    return super.getAttributeNames();
  }

  public @Nullable String getCharacterEncoding() {
    return this.characterEncoding;
  }

  public void setCharacterEncoding(@Nullable String characterEncoding) {
    this.characterEncoding = characterEncoding;
    updateContentTypeHeader();
  }

  private void updateContentTypeHeader() {
    if (StringUtils.isNotEmpty(this.contentType)) {
      String value = this.contentType;
      if (StringUtils.isNotEmpty(this.characterEncoding) && !this.contentType.toLowerCase(Locale.ROOT).contains(CHARSET_PREFIX)) {
        value += ';' + CHARSET_PREFIX + this.characterEncoding;
      }
      doAddHeaderValue(HttpHeaders.CONTENT_TYPE, value, true);
    }
  }

  /**
   * Set the content of the request body as a byte array.
   * <p>If the supplied byte array represents text such as XML or JSON, the
   * {@link #setCharacterEncoding character encoding} should typically be
   * set as well.
   *
   * @see #setCharacterEncoding(String)
   * @see #getContentAsByteArray()
   * @see #getContentAsString()
   */
  public void setContent(byte @Nullable [] content) {
    this.content = content;
    this.inputStream = null;
    this.reader = null;
  }

  /**
   * Get the content of the request body as a byte array.
   *
   * @return the content as a byte array (potentially {@code null})
   * @see #setContent(byte[])
   * @see #getContentAsString()
   */
  public byte @Nullable [] getContentAsByteArray() {
    return this.content;
  }

  /**
   * Get the content of the request body as a {@code String}, using the configured
   * {@linkplain #getCharacterEncoding character encoding}.
   *
   * @return the content as a {@code String}, potentially {@code null}
   * @throws IllegalStateException if the character encoding has not been set
   * @throws UnsupportedEncodingException if the character encoding is not supported
   * @see #setContent(byte[])
   * @see #setCharacterEncoding(String)
   * @see #getContentAsByteArray()
   */
  public @Nullable String getContentAsString() throws IllegalStateException, UnsupportedEncodingException {
    Assert.state(this.characterEncoding != null,
            "Cannot get content as a String for a null character encoding. " +
                    "Consider setting the characterEncoding in the request.");

    if (this.content == null) {
      return null;
    }
    return new String(this.content, this.characterEncoding);
  }

  public int getContentLength() {
    return (this.content != null ? this.content.length : -1);
  }

  public long getContentLengthLong() {
    return getContentLength();
  }

  public void setContentType(@Nullable String contentType) {
    this.contentType = contentType;
    if (contentType != null) {
      try {
        MediaType mediaType = MediaType.parseMediaType(contentType);
        if (mediaType.getCharset() != null) {
          this.characterEncoding = mediaType.getCharset().name();
        }
      }
      catch (IllegalArgumentException ex) {
        // Try to get charset value anyway
        int charsetIndex = contentType.toLowerCase(Locale.ROOT).indexOf(CHARSET_PREFIX);
        if (charsetIndex != -1) {
          this.characterEncoding = contentType.substring(charsetIndex + CHARSET_PREFIX.length());
        }
      }
      updateContentTypeHeader();
    }
  }

  public @Nullable String getContentType() {
    return this.contentType;
  }

  public MockInputStream getInputStream() {
    if (this.inputStream != null) {
      return this.inputStream;
    }
    else if (this.reader != null) {
      throw new IllegalStateException(
              "Cannot call getInputStream() after getReader() has already been called for the current request");
    }

    this.inputStream = (this.content != null ?
            new DelegatingMockInputStream(new ByteArrayInputStream(this.content)) :
            new DelegatingMockInputStream(InputStream.nullInputStream()));
    return this.inputStream;
  }

  /**
   * Set a single value for the specified HTTP parameter.
   * <p>If there are already one or more values registered for the given
   * parameter name, they will be replaced.
   */
  public void setParameter(String name, String value) {
    setParameter(name, new String[] { value });
  }

  /**
   * Set an array of values for the specified HTTP parameter.
   * <p>If there are already one or more values registered for the given
   * parameter name, they will be replaced.
   */
  public void setParameter(String name, String... values) {
    Assert.notNull(name, "Parameter name is required");
    this.parameters.put(name, values);
  }

  /**
   * Set all provided parameters <strong>replacing</strong> any existing
   * values for the provided parameter names. To add without replacing
   * existing values, use {@link #addParameters(java.util.Map)}.
   */
  public void setParameters(Map<String, ?> params) {
    Assert.notNull(params, "Parameter map is required");
    params.forEach((key, value) -> {
      if (value instanceof String str) {
        setParameter(key, str);
      }
      else if (value instanceof String[] strings) {
        setParameter(key, strings);
      }
      else {
        throw new IllegalArgumentException(
                "Parameter map value must be single value " + " or array of type [" + String.class.getName() + "]");
      }
    });
  }

  /**
   * Add a single value for the specified HTTP parameter.
   * <p>If there are already one or more values registered for the given
   * parameter name, the given value will be added to the end of the list.
   */
  public void addParameter(String name, @Nullable String value) {
    addParameter(name, new String[] { value });
  }

  /**
   * Add an array of values for the specified HTTP parameter.
   * <p>If there are already one or more values registered for the given
   * parameter name, the given values will be added to the end of the list.
   */
  public void addParameter(String name, String... values) {
    Assert.notNull(name, "Parameter name is required");
    String[] oldArr = this.parameters.get(name);
    if (oldArr != null) {
      String[] newArr = new String[oldArr.length + values.length];
      System.arraycopy(oldArr, 0, newArr, 0, oldArr.length);
      System.arraycopy(values, 0, newArr, oldArr.length, values.length);
      this.parameters.put(name, newArr);
    }
    else {
      this.parameters.put(name, values);
    }
  }

  /**
   * Add all provided parameters <strong>without</strong> replacing any
   * existing values. To replace existing values, use
   * {@link #setParameters(java.util.Map)}.
   */
  public void addParameters(Map<String, ?> params) {
    Assert.notNull(params, "Parameter map is required");
    params.forEach((key, value) -> {
      if (value instanceof String str) {
        addParameter(key, str);
      }
      else if (value instanceof String[] strings) {
        addParameter(key, strings);
      }
      else {
        throw new IllegalArgumentException("Parameter map value must be single value " +
                " or array of type [" + String.class.getName() + "]");
      }
    });
  }

  /**
   * Remove already registered values for the specified HTTP parameter, if any.
   */
  public void removeParameter(String name) {
    Assert.notNull(name, "Parameter name is required");
    this.parameters.remove(name);
  }

  /**
   * Remove all existing parameters.
   */
  public void removeAllParameters() {
    this.parameters.clear();
  }

  public @Nullable String getParameter(String name) {
    Assert.notNull(name, "Parameter name is required");
    String[] arr = this.parameters.get(name);
    return (arr != null && arr.length > 0 ? arr[0] : null);
  }

  public Enumeration<String> getParameterNames() {
    return Collections.enumeration(this.parameters.keySet());
  }

  public String @Nullable [] getParameterValues(String name) {
    Assert.notNull(name, "Parameter name is required");
    return this.parameters.get(name);
  }

  public Map<String, String[]> getParameterMap() {
    return Collections.unmodifiableMap(this.parameters);
  }

  public void setProtocol(String protocol) {
    this.protocol = protocol;
  }

  public String getProtocol() {
    return this.protocol;
  }

  public void setScheme(String scheme) {
    this.scheme = scheme;
  }

  public String getScheme() {
    return this.scheme;
  }

  public void setServerName(String serverName) {
    this.serverName = serverName;
  }

  public String getServerName() {
    String rawHostHeader = getHeader(HttpHeaders.HOST);
    String host = rawHostHeader;
    if (host != null) {
      host = host.trim();
      if (host.startsWith("[")) {
        int indexOfClosingBracket = host.indexOf(']');
        Assert.state(indexOfClosingBracket > -1, () -> "Invalid Host header: " + rawHostHeader);
        host = host.substring(0, indexOfClosingBracket + 1);
      }
      else if (host.contains(":")) {
        host = host.substring(0, host.indexOf(':'));
      }
      return host;
    }

    // else
    return this.serverName;
  }

  public void setServerPort(int serverPort) {
    this.serverPort = serverPort;
  }

  public int getServerPort() {
    String rawHostHeader = getHeader(HttpHeaders.HOST);
    String host = rawHostHeader;
    if (host != null) {
      host = host.trim();
      int idx;
      if (host.startsWith("[")) {
        int indexOfClosingBracket = host.indexOf(']');
        Assert.state(indexOfClosingBracket > -1, () -> "Invalid Host header: " + rawHostHeader);
        idx = host.indexOf(':', indexOfClosingBracket);
      }
      else {
        idx = host.indexOf(':');
      }
      if (idx != -1) {
        return Integer.parseInt(host, idx + 1, host.length(), 10);
      }
    }

    // else
    return this.serverPort;
  }

  public BufferedReader getReader() throws UnsupportedEncodingException {
    if (this.reader != null) {
      return this.reader;
    }
    else if (this.inputStream != null) {
      throw new IllegalStateException(
              "Cannot call getReader() after getInputStream() has already been called for the current request");
    }

    if (this.content != null) {
      InputStream sourceStream = new ByteArrayInputStream(this.content);
      Reader sourceReader = (this.characterEncoding != null) ?
              new InputStreamReader(sourceStream, this.characterEncoding) :
              new InputStreamReader(sourceStream);
      this.reader = new BufferedReader(sourceReader);
    }
    else {
      this.reader = EMPTY_BUFFERED_READER;
    }
    return this.reader;
  }

  public void setRemoteAddr(String remoteAddr) {
    this.remoteAddr = remoteAddr;
  }

  public String getRemoteAddr() {
    return this.remoteAddr;
  }

  public void setRemoteHost(String remoteHost) {
    this.remoteHost = remoteHost;
  }

  public String getRemoteHost() {
    return this.remoteHost;
  }

  public void setAttribute(String name, @Nullable Object value) {
    checkActive();
    super.setAttribute(name, value);
  }

  public @Nullable Object removeAttribute(String name) {
    checkActive();
    return super.removeAttribute(name);
  }

  /**
   * Add a new preferred locale, before any existing locales.
   *
   * @see #setPreferredLocales
   */
  public void addPreferredLocale(Locale locale) {
    Assert.notNull(locale, "Locale is required");
    this.locales.addFirst(locale);
    updateAcceptLanguageHeader();
  }

  /**
   * Set the list of preferred locales, in descending order, effectively replacing
   * any existing locales.
   *
   * @see #addPreferredLocale
   * @since 4.0
   */
  public void setPreferredLocales(List<Locale> locales) {
    Assert.notEmpty(locales, "Locale list must not be empty");
    this.locales.clear();
    this.locales.addAll(locales);
    updateAcceptLanguageHeader();
  }

  private void updateAcceptLanguageHeader() {
    HttpHeaders headers = HttpHeaders.forWritable();
    headers.setAcceptLanguageAsLocales(this.locales);
    doAddHeaderValue(HttpHeaders.ACCEPT_LANGUAGE, headers.getFirst(HttpHeaders.ACCEPT_LANGUAGE), true);
  }

  /**
   * Return the first preferred {@linkplain Locale locale} configured
   * in this mock request.
   * <p>If no locales have been explicitly configured, the default,
   * preferred {@link Locale} for the <em>server</em> mocked by this
   * request is {@link Locale#ENGLISH}.
   * <p>In contrast to the Mock specification, this mock implementation
   * does <strong>not</strong> take into consideration any locales
   * specified via the {@code Accept-Language} header.
   *
   * @see #addPreferredLocale(Locale)
   * @see #setPreferredLocales(List)
   */
  public Locale getLocale() {
    return this.locales.getFirst();
  }

  /**
   * Return an {@linkplain Enumeration enumeration} of the preferred
   * {@linkplain Locale locales} configured in this mock request.
   * <p>If no locales have been explicitly configured, the default,
   * preferred {@link Locale} for the <em>server</em> mocked by this
   * request is {@link Locale#ENGLISH}.
   * <p>In contrast to the Mock specification, this mock implementation
   * does <strong>not</strong> take into consideration any locales
   * specified via the {@code Accept-Language} header.
   *
   * @see #addPreferredLocale(Locale)
   * @see #setPreferredLocales(List)
   */
  public Enumeration<Locale> getLocales() {
    return Collections.enumeration(this.locales);
  }

  /**
   * Set the boolean {@code secure} flag indicating whether the mock request
   * was made using a secure channel, such as HTTPS.
   *
   * @see #isSecure()
   * @see #getScheme()
   * @see #setScheme(String)
   */
  public void setSecure(boolean secure) {
    this.secure = secure;
  }

  /**
   * Return {@code true} if the {@link #setSecure secure} flag has been set
   * to {@code true} or if the {@link #getScheme scheme} is {@code https}.
   */
  public boolean isSecure() {
    return (this.secure || HTTPS.equalsIgnoreCase(this.scheme));
  }

  public void setRemotePort(int remotePort) {
    this.remotePort = remotePort;
  }

  public int getRemotePort() {
    return this.remotePort;
  }

  public void setLocalName(String localName) {
    this.localName = localName;
  }

  public String getLocalName() {
    return this.localName;
  }

  public void setLocalAddr(String localAddr) {
    this.localAddr = localAddr;
  }

  public String getLocalAddr() {
    return this.localAddr;
  }

  public void setLocalPort(int localPort) {
    this.localPort = localPort;
  }

  public int getLocalPort() {
    return this.localPort;
  }

  /** Start asynchronous processing without an associated response. */
  public MockAsyncContext startAsync() {
    return startAsync(null);
  }

  /**
   * Start a new asynchronous lifecycle for this request and the given response.
   *
   * @throws IllegalStateException if async support is disabled
   */
  public synchronized MockAsyncContext startAsync(@Nullable MockResponse response) {
    Assert.state(this.asyncSupported, "Async not supported");
    MockAsyncContext context = new MockAsyncContext(this, response);
    this.asyncContext = context;
    this.asyncStarted = true;
    return context;
  }

  public synchronized void setAsyncStarted(boolean asyncStarted) {
    this.asyncStarted = asyncStarted;
  }

  synchronized void finishAsync(MockAsyncContext context) {
    if (this.asyncContext == context || this.asyncContext == null) {
      this.asyncStarted = false;
    }
  }

  synchronized boolean resumeAsync(MockAsyncContext context) {
    if (this.asyncContext != context) {
      return false;
    }
    this.asyncStarted = false;
    return true;
  }

  public boolean isAsyncStarted() {
    return this.asyncStarted;
  }

  public void setAsyncSupported(boolean asyncSupported) {
    this.asyncSupported = asyncSupported;
  }

  public boolean isAsyncSupported() {
    return this.asyncSupported;
  }

  public synchronized void setAsyncContext(@Nullable MockAsyncContext asyncContext) {
    this.asyncContext = asyncContext;
  }

  /** Return the lifecycle associated with the most recent async processing. */
  public @Nullable MockAsyncContext getAsyncContext() {
    return this.asyncContext;
  }

  /** Select how the mock request will enter the processing chain. */
  public void setDispatchType(MockDispatchType dispatchType) {
    Assert.notNull(dispatchType, "Dispatch type is required");
    this.dispatchType = dispatchType;
  }

  /** Return the selected mode of request processing. */
  public MockDispatchType getDispatchType() {
    return this.dispatchType;
  }

  public String getRequestId() {
    return "";
  }

  public String getProtocolRequestId() {
    return "";
  }

  // ---------------------------------------------------------------------
  // MockRequest interface
  // ---------------------------------------------------------------------

  public void setAuthType(@Nullable String authType) {
    this.authType = authType;
  }

  public @Nullable String getAuthType() {
    return this.authType;
  }

  public void setCookies(Cookie @Nullable ... cookies) {
    this.cookies = (ObjectUtils.isEmpty(cookies) ? null : cookies);
    if (this.cookies == null) {
      removeHeader(HttpHeaders.COOKIE);
    }
    else {
      doAddHeaderValue(HttpHeaders.COOKIE, encodeCookies(this.cookies), true);
    }
  }

  private static String encodeCookies(Cookie... cookies) {
    return Arrays.stream(cookies)
            .map(c -> c.getName() + '=' + (c.getValue() == null ? "" : c.getValue()))
            .collect(Collectors.joining("; "));
  }

  public Cookie @Nullable [] getCookies() {
    return this.cookies;
  }

  /**
   * Add an HTTP header entry for the given name.
   * <p>While this method can take any {@code Object} as a parameter,
   * it is recommended to use the following types:
   * <ul>
   * <li>String or any Object to be converted using {@code toString()}; see {@link #getHeader}.</li>
   * <li>String, Number, or Date for date headers; see {@link #getDateHeader}.</li>
   * <li>String or Number for integer headers; see {@link #getIntHeader}.</li>
   * <li>{@code String[]} or {@code Collection<String>} for multiple values; see {@link #getHeaders}.</li>
   * </ul>
   *
   * @see #getHeaderNames
   * @see #getHeaders
   * @see #getHeader
   * @see #getDateHeader
   */
  public void addHeader(String name, Object value) {
    if (HttpHeaders.CONTENT_TYPE.equalsIgnoreCase(name) &&
            !this.headers.containsKey(HttpHeaders.CONTENT_TYPE)) {
      setContentType(value.toString());
    }
    else if (HttpHeaders.ACCEPT_LANGUAGE.equalsIgnoreCase(name) &&
            !this.headers.containsKey(HttpHeaders.ACCEPT_LANGUAGE)) {
      try {
        HttpHeaders headers = HttpHeaders.forWritable();
        headers.add(HttpHeaders.ACCEPT_LANGUAGE, value.toString());
        List<Locale> locales = headers.getAcceptLanguageAsLocales();
        this.locales.clear();
        this.locales.addAll(locales);
        if (this.locales.isEmpty()) {
          this.locales.add(Locale.ENGLISH);
        }
      }
      catch (IllegalArgumentException ex) {
        // Invalid Accept-Language format -> just store plain header
      }
      doAddHeaderValue(name, value, true);
    }
    else {
      doAddHeaderValue(name, value, false);
    }
  }

  private void doAddHeaderValue(String name, @Nullable Object value, boolean replace) {
    HeaderValueHolder header = this.headers.get(name);
    Assert.notNull(value, "Header value is required");
    if (header == null || replace) {
      header = new HeaderValueHolder();
      this.headers.put(name, header);
    }
    if (value instanceof Collection<?> collection) {
      header.addValues(collection);
    }
    else if (value.getClass().isArray()) {
      header.addValueArray(value);
    }
    else {
      header.addValue(value);
    }
  }

  /**
   * Remove already registered entries for the specified HTTP header, if any.
   */
  public void removeHeader(String name) {
    Assert.notNull(name, "Header name is required");
    this.headers.remove(name);
  }

  /**
   * Return the long timestamp for the date header with the given {@code name}.
   * <p>If the internal value representation is a String, this method will try
   * to parse it as a date using the supported date formats:
   * <ul>
   * <li>"EEE, dd MMM yyyy HH:mm:ss zzz"</li>
   * <li>"EEE, dd-MMM-yy HH:mm:ss zzz"</li>
   * <li>"EEE MMM dd HH:mm:ss yyyy"</li>
   * </ul>
   *
   * @param name the header name
   * @see <a href="https://tools.ietf.org/html/rfc7231#section-7.1.1.1">Section 7.1.1.1 of RFC 7231</a>
   */
  public long getDateHeader(String name) {
    HeaderValueHolder header = this.headers.get(name);
    Object value = (header != null ? header.getValue() : null);
    if (value instanceof Date date) {
      return date.getTime();
    }
    else if (value instanceof Number number) {
      return number.longValue();
    }
    else if (value instanceof String str) {
      return parseDateHeader(name, str);
    }
    else if (value != null) {
      throw new IllegalArgumentException(
              "Value for header '" + name + "' is not a Date, Number, or String: " + value);
    }
    else {
      return -1L;
    }
  }

  private long parseDateHeader(String name, String value) {
    for (String dateFormat : DATE_FORMATS) {
      SimpleDateFormat simpleDateFormat = new SimpleDateFormat(dateFormat, Locale.US);
      simpleDateFormat.setTimeZone(GMT);
      try {
        return simpleDateFormat.parse(value).getTime();
      }
      catch (ParseException ex) {
        // ignore
      }
    }
    throw new IllegalArgumentException("Cannot parse date value '" + value + "' for '" + name + "' header");
  }

  public @Nullable String getHeader(String name) {
    HeaderValueHolder header = this.headers.get(name);
    return (header != null ? header.getStringValue() : null);
  }

  public Enumeration<String> getHeaders(String name) {
    HeaderValueHolder header = this.headers.get(name);
    return Collections.enumeration(header != null ? header.getStringValues() : new LinkedList<>());
  }

  public Enumeration<String> getHeaderNames() {
    return Collections.enumeration(this.headers.keySet());
  }

  public int getIntHeader(String name) {
    HeaderValueHolder header = this.headers.get(name);
    Object value = (header != null ? header.getValue() : null);
    if (value instanceof Number number) {
      return number.intValue();
    }
    else if (value instanceof String str) {
      return Integer.parseInt(str);
    }
    else if (value != null) {
      throw new NumberFormatException("Value for header '" + name + "' is not a Number: " + value);
    }
    else {
      return -1;
    }
  }

  public void setMethod(@Nullable String method) {
    this.method = method;
  }

  public @Nullable String getMethod() {
    return this.method;
  }

  public void setQueryString(@Nullable String queryString) {
    this.queryString = queryString;
  }

  public @Nullable String getQueryString() {
    return this.queryString;
  }

  public void setUserPrincipal(@Nullable Principal userPrincipal) {
    this.userPrincipal = userPrincipal;
  }

  public @Nullable Principal getUserPrincipal() {
    return this.userPrincipal;
  }

  public void addUserRole(String role) {
    this.userRoles.add(role);
  }

  public void setUserRoles(String... roles) {
    this.userRoles.clear();
    Collections.addAll(this.userRoles, roles);
  }

  public Set<String> getUserRoles() {
    return Collections.unmodifiableSet(this.userRoles);
  }

  public boolean isUserInRole(String role) {
    return (this.userRoles.contains(role));
  }

  public void setRequestedSessionId(@Nullable String requestedSessionId) {
    this.requestedSessionId = requestedSessionId;
  }

  public @Nullable String getRequestedSessionId() {
    return this.requestedSessionId;
  }

  public void setRequestURI(@Nullable String requestURI) {
    this.requestURI = requestURI;
  }

  public @Nullable String getRequestURI() {
    return this.requestURI;
  }

  /**
   * Set the original URI template used to prepare the request, if any.
   *
   * @param uriTemplate the URI template used to set up the request, if any
   */
  public void setUriTemplate(@Nullable String uriTemplate) {
    this.uriTemplate = uriTemplate;
  }

  /**
   * Return the original URI template used to prepare the request, if any.
   */
  public @Nullable String getUriTemplate() {
    return this.uriTemplate;
  }

  public StringBuffer getRequestURL() {
    String scheme = getScheme();
    String server = getServerName();
    int port = getServerPort();
    String uri = getRequestURI();

    StringBuffer url = new StringBuffer(scheme).append("://").append(server);
    if (port > 0 && ((HTTP.equalsIgnoreCase(scheme) && port != 80) ||
            (HTTPS.equalsIgnoreCase(scheme) && port != 443))) {
      url.append(':').append(port);
    }
    if (StringUtils.hasText(uri)) {
      url.append(uri);
    }
    return url;
  }

  public void setSession(Session session) {
    this.session = session;
    if (session instanceof MockSession mockSession) {
      mockSession.access();
    }
  }

  @Contract("true -> !null")
  public @Nullable Session getSession(boolean create) {
    checkActive();
    // Reset session if invalidated.
    if (this.session instanceof MockSession mockSession && mockSession.isInvalid()) {
      this.session = null;
    }
    // Create new session if necessary.
    if (this.session == null && create) {
      this.session = new MockSession();
    }
    return this.session;
  }

  public Session getSession() {
    return getSession(true);
  }

  public String changeSessionId() {
    Assert.isTrue(this.session != null, "The request does not have a session");
    if (this.session instanceof MockSession mockSession) {
      return mockSession.changeSessionId();
    }
    return this.session.getId();
  }

  public void setRequestedSessionIdValid(boolean requestedSessionIdValid) {
    this.requestedSessionIdValid = requestedSessionIdValid;
  }

  public boolean isRequestedSessionIdValid() {
    if (this.requestedSessionIdValid != null) {
      return this.requestedSessionIdValid;
    }
    String requestedId = getRequestedSessionId();
    if (requestedId == null) {
      return false;
    }
    Session currentSession = getSession(false);
    return currentSession != null && requestedId.equals(currentSession.getId());
  }

  public void setRequestedSessionIdFromCookie(boolean requestedSessionIdFromCookie) {
    this.requestedSessionIdFromCookie = requestedSessionIdFromCookie;
  }

  public boolean isRequestedSessionIdFromCookie() {
    return this.requestedSessionIdFromCookie;
  }

  public void setRequestedSessionIdFromURL(boolean requestedSessionIdFromURL) {
    this.requestedSessionIdFromURL = requestedSessionIdFromURL;
  }

  public boolean isRequestedSessionIdFromURL() {
    return this.requestedSessionIdFromURL;
  }

  /**
   * Set the {@link ApplicationContext} that this request runs in.
   *
   * @param applicationContext the application context, or {@code null}
   */
  public void setApplicationContext(@Nullable ApplicationContext applicationContext) {
    this.applicationContext = applicationContext;
  }

  /**
   * Return the {@link ApplicationContext} that this request runs in, if any.
   *
   * @return the application context, or {@code null} if not set
   */
  public @Nullable ApplicationContext getApplicationContext() {
    return this.applicationContext;
  }

  public boolean authenticate(MockResponse response) throws IOException, MockException {
    throw new UnsupportedOperationException();
  }

  public void login(String username, String password) throws MockException {
    throw new UnsupportedOperationException();
  }

  public void logout() throws MockException {
    this.userPrincipal = null;
    this.userRoles.clear();
    this.authType = null;
  }

  public void addPart(Part part) {
    this.parts.add(part.getName(), part);
  }

  public @Nullable Part getPart(String name) {
    return this.parts.getFirst(name);
  }

  public Collection<Part> getParts() {
    List<Part> result = new LinkedList<>();
    for (List<Part> list : this.parts.values()) {
      result.addAll(list);
    }
    return result;
  }

}
