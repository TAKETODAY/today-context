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

package infra.http;

import org.jspecify.annotations.Nullable;

import java.io.Serializable;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.Charset;
import java.nio.charset.CharsetEncoder;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoField;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.StringJoiner;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;

import infra.lang.Contract;
import infra.lang.Modifiable;
import infra.lang.Unmodifiable;
import infra.util.Assert;
import infra.util.CollectionUtils;
import infra.util.MultiValueMap;
import infra.util.ObjectUtils;
import infra.util.StringUtils;

import static java.time.format.DateTimeFormatter.ofPattern;

/**
 * A data structure representing HTTP request or response headers, mapping String header names
 * to a list of String values, also offering accessors for common application-level data types.
 *
 * <p>In addition to the regular methods defined by {@link Map}, this class offers many common
 * convenience methods, for example:
 * <ul>
 * <li>{@link #getFirst(String)} returns the first value associated with a given header name</li>
 * <li>{@link #add(String, String)} adds a header value to the list of values for a header name</li>
 * <li>{@link #setOrRemove(String, String)} sets the header value to a single string value</li>
 * </ul>
 *
 * <p>This class is meant to reference "well-known" headers supported by Infra.
 * If your application or library relies on other headers defined in RFCs,
 * please use methods that accept the header name as a parameter.
 *
 * @author Arjen Poutsma
 * @author Sebastien Deleuze
 * @author Brian Clozel
 * @author Juergen Hoeller
 * @author Josh Long
 * @author Sam Brannen
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public abstract class HttpHeaders implements Serializable {

  /**
   * The HTTP {@code Accept} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7231#section-5.3.2">Section 5.3.2 of RFC 7231</a>
   */
  public static final String ACCEPT = "Accept";
  /**
   * The HTTP {@code Accept-Charset} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7231#section-5.3.3">Section 5.3.3 of RFC 7231</a>
   */
  public static final String ACCEPT_CHARSET = "Accept-Charset";
  /**
   * The HTTP {@code Accept-Encoding} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7231#section-5.3.4">Section 5.3.4 of RFC 7231</a>
   */
  public static final String ACCEPT_ENCODING = "Accept-Encoding";
  /**
   * The HTTP {@code Accept-Language} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7231#section-5.3.5">Section 5.3.5 of RFC 7231</a>
   */
  public static final String ACCEPT_LANGUAGE = "Accept-Language";
  /**
   * The HTTP {@code Accept-Patch} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc5789#section-3.1">Section 3.1 of RFC 5789</a>
   */
  public static final String ACCEPT_PATCH = "Accept-Patch";

  /**
   * The HTTP {@code Accept-Query} header field name.
   *
   * @see <a href="https://www.rfc-editor.org/rfc/rfc10008.html#section-3">Section 3 of RFC 10008</a>
   */
  public static final String ACCEPT_QUERY = "Accept-Query";
  /**
   * The HTTP {@code Accept-Ranges} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7233#section-2.3">Section 5.3.5 of RFC 7233</a>
   */
  public static final String ACCEPT_RANGES = "Accept-Ranges";
  /**
   * The CORS {@code Access-Control-Allow-Credentials} response header field name.
   *
   * @see <a href="https://www.w3.org/TR/cors/">CORS W3C recommendation</a>
   */
  public static final String ACCESS_CONTROL_ALLOW_CREDENTIALS = "Access-Control-Allow-Credentials";
  /**
   * The CORS {@code Access-Control-Allow-Headers} response header field name.
   *
   * @see <a href="https://www.w3.org/TR/cors/">CORS W3C recommendation</a>
   */
  public static final String ACCESS_CONTROL_ALLOW_HEADERS = "Access-Control-Allow-Headers";
  /**
   * The CORS {@code Access-Control-Allow-Methods} response header field name.
   *
   * @see <a href="https://www.w3.org/TR/cors/">CORS W3C recommendation</a>
   */
  public static final String ACCESS_CONTROL_ALLOW_METHODS = "Access-Control-Allow-Methods";
  /**
   * The CORS {@code Access-Control-Allow-Origin} response header field name.
   *
   * @see <a href="https://www.w3.org/TR/cors/">CORS W3C recommendation</a>
   */
  public static final String ACCESS_CONTROL_ALLOW_ORIGIN = "Access-Control-Allow-Origin";
  /**
   * The CORS {@code Access-Control-Expose-Headers} response header field name.
   *
   * @see <a href="https://www.w3.org/TR/cors/">CORS W3C recommendation</a>
   */
  public static final String ACCESS_CONTROL_EXPOSE_HEADERS = "Access-Control-Expose-Headers";
  /**
   * The CORS {@code Access-Control-Max-Age} response header field name.
   *
   * @see <a href="https://www.w3.org/TR/cors/">CORS W3C recommendation</a>
   */
  public static final String ACCESS_CONTROL_MAX_AGE = "Access-Control-Max-Age";
  /**
   * The CORS {@code Access-Control-Request-Headers} request header field name.
   *
   * @see <a href="https://www.w3.org/TR/cors/">CORS W3C recommendation</a>
   */
  public static final String ACCESS_CONTROL_REQUEST_HEADERS = "Access-Control-Request-Headers";
  /**
   * The CORS {@code Access-Control-Request-Method} request header field name.
   *
   * @see <a href="https://www.w3.org/TR/cors/">CORS W3C recommendation</a>
   */
  public static final String ACCESS_CONTROL_REQUEST_METHOD = "Access-Control-Request-Method";
  /**
   * The HTTP {@code Age} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7234#section-5.1">Section 5.1 of RFC 7234</a>
   */
  public static final String AGE = "Age";
  /**
   * The HTTP {@code Allow} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7231#section-7.4.1">Section 7.4.1 of RFC 7231</a>
   */
  public static final String ALLOW = "Allow";
  /**
   * The HTTP {@code Authorization} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7235#section-4.2">Section 4.2 of RFC 7235</a>
   */
  public static final String AUTHORIZATION = "Authorization";
  /**
   * The HTTP {@code Cache-Control} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7234#section-5.2">Section 5.2 of RFC 7234</a>
   */
  public static final String CACHE_CONTROL = "Cache-Control";
  /**
   * The HTTP {@code Connection} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7230#section-6.1">Section 6.1 of RFC 7230</a>
   */
  public static final String CONNECTION = "Connection";
  /**
   * The HTTP {@code Content-Encoding} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7231#section-3.1.2.2">Section 3.1.2.2 of RFC 7231</a>
   */
  public static final String CONTENT_ENCODING = "Content-Encoding";
  /**
   * The HTTP {@code Content-Disposition} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc6266">RFC 6266</a>
   */
  public static final String CONTENT_DISPOSITION = "Content-Disposition";
  /**
   * The HTTP {@code Content-Language} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7231#section-3.1.3.2">Section 3.1.3.2 of RFC 7231</a>
   */
  public static final String CONTENT_LANGUAGE = "Content-Language";
  /**
   * The HTTP {@code Content-Length} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7230#section-3.3.2">Section 3.3.2 of RFC 7230</a>
   */
  public static final String CONTENT_LENGTH = "Content-Length";
  /**
   * The HTTP {@code Content-Location} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7231#section-3.1.4.2">Section 3.1.4.2 of RFC 7231</a>
   */
  public static final String CONTENT_LOCATION = "Content-Location";
  /**
   * The HTTP {@code Content-Range} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7233#section-4.2">Section 4.2 of RFC 7233</a>
   */
  public static final String CONTENT_RANGE = "Content-Range";
  /**
   * The HTTP {@code Content-Type} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7231#section-3.1.1.5">Section 3.1.1.5 of RFC 7231</a>
   */
  public static final String CONTENT_TYPE = "Content-Type";
  /**
   * The HTTP {@code Cookie} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc2109#section-4.3.4">Section 4.3.4 of RFC 2109</a>
   */
  public static final String COOKIE = "Cookie";
  /**
   * The HTTP {@code Date} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7231#section-7.1.1.2">Section 7.1.1.2 of RFC 7231</a>
   */
  public static final String DATE = "Date";
  /**
   * The HTTP {@code ETag} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7232#section-2.3">Section 2.3 of RFC 7232</a>
   */
  public static final String ETAG = "ETag";
  /**
   * The HTTP {@code Expect} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7231#section-5.1.1">Section 5.1.1 of RFC 7231</a>
   */
  public static final String EXPECT = "Expect";
  /**
   * The HTTP {@code Expires} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7234#section-5.3">Section 5.3 of RFC 7234</a>
   */
  public static final String EXPIRES = "Expires";
  /**
   * The HTTP {@code From} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7231#section-5.5.1">Section 5.5.1 of RFC 7231</a>
   */
  public static final String FROM = "From";
  /**
   * The HTTP {@code Host} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7230#section-5.4">Section 5.4 of RFC 7230</a>
   */
  public static final String HOST = "Host";
  /**
   * The HTTP {@code If-Match} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7232#section-3.1">Section 3.1 of RFC 7232</a>
   */
  public static final String IF_MATCH = "If-Match";
  /**
   * The HTTP {@code If-Modified-Since} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7232#section-3.3">Section 3.3 of RFC 7232</a>
   */
  public static final String IF_MODIFIED_SINCE = "If-Modified-Since";
  /**
   * The HTTP {@code If-None-Match} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7232#section-3.2">Section 3.2 of RFC 7232</a>
   */
  public static final String IF_NONE_MATCH = "If-None-Match";
  /**
   * The HTTP {@code If-Range} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7233#section-3.2">Section 3.2 of RFC 7233</a>
   */
  public static final String IF_RANGE = "If-Range";
  /**
   * The HTTP {@code If-Unmodified-Since} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7232#section-3.4">Section 3.4 of RFC 7232</a>
   */
  public static final String IF_UNMODIFIED_SINCE = "If-Unmodified-Since";
  /**
   * The HTTP {@code Last-Modified} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7232#section-2.2">Section 2.2 of RFC 7232</a>
   */
  public static final String LAST_MODIFIED = "Last-Modified";
  /**
   * The HTTP {@code Link} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc5988">RFC 5988</a>
   */
  public static final String LINK = "Link";
  /**
   * The HTTP {@code Location} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7231#section-7.1.2">Section 7.1.2 of RFC 7231</a>
   */
  public static final String LOCATION = "Location";
  /**
   * The HTTP {@code Max-Forwards} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7231#section-5.1.2">Section 5.1.2 of RFC 7231</a>
   */
  public static final String MAX_FORWARDS = "Max-Forwards";
  /**
   * The HTTP {@code Origin} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc6454">RFC 6454</a>
   */
  public static final String ORIGIN = "Origin";
  /**
   * The HTTP {@code Pragma} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7234#section-5.4">Section 5.4 of RFC 7234</a>
   */
  public static final String PRAGMA = "Pragma";
  /**
   * The HTTP {@code Proxy-Authenticate} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7235#section-4.3">Section 4.3 of RFC 7235</a>
   */
  public static final String PROXY_AUTHENTICATE = "Proxy-Authenticate";
  /**
   * The HTTP {@code Proxy-Authorization} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7235#section-4.4">Section 4.4 of RFC 7235</a>
   */
  public static final String PROXY_AUTHORIZATION = "Proxy-Authorization";
  /**
   * The HTTP {@code Range} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7233#section-3.1">Section 3.1 of RFC 7233</a>
   */
  public static final String RANGE = "Range";
  /**
   * The HTTP {@code Referer} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7231#section-5.5.2">Section 5.5.2 of RFC 7231</a>
   */
  public static final String REFERER = "Referer";
  /**
   * The HTTP {@code Retry-After} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7231#section-7.1.3">Section 7.1.3 of RFC 7231</a>
   */
  public static final String RETRY_AFTER = "Retry-After";
  /**
   * The HTTP {@code Server} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7231#section-7.4.2">Section 7.4.2 of RFC 7231</a>
   */
  public static final String SERVER = "Server";
  /**
   * The HTTP {@code Set-Cookie} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc2109#section-4.2.2">Section 4.2.2 of RFC 2109</a>
   */
  public static final String SET_COOKIE = "Set-Cookie";
  /**
   * The HTTP {@code Set-Cookie2} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc2965">RFC 2965</a>
   */
  public static final String SET_COOKIE2 = "Set-Cookie2";
  /**
   * The HTTP {@code TE} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7230#section-4.3">Section 4.3 of RFC 7230</a>
   */
  public static final String TE = "TE";
  /**
   * The HTTP {@code Trailer} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7230#section-4.4">Section 4.4 of RFC 7230</a>
   */
  public static final String TRAILER = "Trailer";
  /**
   * The HTTP {@code Transfer-Encoding} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7230#section-3.3.1">Section 3.3.1 of RFC 7230</a>
   */
  public static final String TRANSFER_ENCODING = "Transfer-Encoding";
  /**
   * The HTTP {@code Upgrade} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7230#section-6.7">Section 6.7 of RFC 7230</a>
   */
  public static final String UPGRADE = "Upgrade";
  /**
   * The HTTP {@code User-Agent} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7231#section-5.5.3">Section 5.5.3 of RFC 7231</a>
   */
  public static final String USER_AGENT = "User-Agent";
  /**
   * The HTTP {@code Vary} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7231#section-7.1.4">Section 7.1.4 of RFC 7231</a>
   */
  public static final String VARY = "Vary";
  /**
   * The HTTP {@code Via} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7230#section-5.7.1">Section 5.7.1 of RFC 7230</a>
   */
  public static final String VIA = "Via";
  /**
   * The HTTP {@code Warning} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7234#section-5.5">Section 5.5 of RFC 7234</a>
   */
  public static final String WARNING = "Warning";
  /**
   * The HTTP {@code WWW-Authenticate} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7235#section-4.1">Section 4.1 of RFC 7235</a>
   */
  public static final String WWW_AUTHENTICATE = "WWW-Authenticate";

  // WebSocket

  /**
   * The WebSocket {@code Sec-WebSocket-Origin} header field name.
   *
   * @see <a href="https://tools.ietf.org/html/draft-ietf-hybi-thewebsocketprotocol-10">Draft IETF HyBi WebSocket Protocol</a>
   */
  public static final String SEC_WEBSOCKET_ORIGIN = "Sec-WebSocket-Origin";

  /**
   * The WebSocket {@code Sec-WebSocket-Accept} header field name.
   */
  public static final String SEC_WEBSOCKET_ACCEPT = "Sec-WebSocket-Accept";

  /**
   * The WebSocket {@code Sec-WebSocket-Version} header field name.
   */
  public static final String SEC_WEBSOCKET_VERSION = "Sec-WebSocket-Version";

  /**
   * The WebSocket {@code Sec-WebSocket-Protocol} header field name.
   */
  public static final String SEC_WEBSOCKET_PROTOCOL = "Sec-WebSocket-Protocol";

  /**
   * The WebSocket {@code Sec-WebSocket-Extensions} header field name.
   */
  public static final String SEC_WEBSOCKET_EXTENSIONS = "Sec-WebSocket-Extensions";

  /**
   * The WebSocket {@code Sec-WebSocket-Key} header field name.
   */
  public static final String SEC_WEBSOCKET_KEY = "Sec-WebSocket-Key";

  //  ====================
  // Header values

  public static final String NONE = "none";
  public static final String GZIP = "gzip";
  public static final String BYTES = "bytes";
  public static final String CLOSE = "close";
  public static final String PUBLIC = "public";
  public static final String BASE64 = "base64";
  public static final String BINARY = "binary";
  public static final String CHUNKED = "chunked";
  public static final String CHARSET = "charset";
  public static final String MAX_AGE = "max-age";
  public static final String DEFLATE = "deflate";
  public static final String PRIVATE = "private";
  public static final String BOUNDARY = "boundary";
  public static final String IDENTITY = "identity";
  public static final String NO_CACHE = "no-cache";
  public static final String NO_STORE = "no-store";
  public static final String S_MAXAGE = "s-maxage";
  public static final String TRAILERS = "trailers";
  public static final String COMPRESS = "compress";
  public static final String MAX_STALE = "max-stale";
  public static final String MIN_FRESH = "min-fresh";
  public static final String WEBSOCKET = "WebSocket";
  public static final String KEEP_ALIVE = "keep-alive";
  public static final String GZIP_DEFLATE = "gzip,deflate";
  public static final String CONTINUE = "100-continue";
  public static final String NO_TRANSFORM = "no-transform";
  public static final String ONLY_IF_CACHED = "only-if-cached";
  public static final String MUST_REVALIDATE = "must-revalidate";
  public static final String PROXY_REVALIDATE = "proxy-revalidate";
  public static final String QUOTED_PRINTABLE = "quoted-printable";

  public static final DecimalFormatSymbols DECIMAL_FORMAT_SYMBOLS = new DecimalFormatSymbols(Locale.ROOT);

  public static final ZoneId GMT = ZoneId.of("GMT");

  /**
   * Date formats with time zone as specified in the HTTP RFC to use for
   * formatting.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7231#section-7.1.1.1">Section
   * 7.1.1.1 of RFC 7231</a>
   */
  public static final DateTimeFormatter DATE_FORMATTER =
          ofPattern("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US).withZone(GMT);

  /**
   * Date formats with time zone as specified in the HTTP RFC to use for parsing.
   *
   * @see <a href="https://tools.ietf.org/html/rfc7231#section-7.1.1.1">Section
   * 7.1.1.1 of RFC 7231</a>
   */
  public static final DateTimeFormatter[] DATE_PARSERS = new DateTimeFormatter[] {
          DateTimeFormatter.RFC_1123_DATE_TIME,
          ofPattern("EEEE, dd-MMM-yy HH:mm:ss zzz", Locale.US),
          ofPattern("EEE MMM dd HH:mm:ss yyyy", Locale.US).withZone(GMT),
          // RFC 9651: Structured Field Values for HTTP
          new DateTimeFormatterBuilder().appendLiteral('@').appendValue(ChronoField.INSTANT_SECONDS).toFormatter(Locale.US).withZone(GMT)
  };

  /**
   * Get the list of header values for the given header name, if any.
   *
   * @param name the header name
   * @return the list of header values, or an empty list
   */
  @Unmodifiable
  public List<String> getOrEmpty(String name) {
    return getOrDefault(name, Collections.emptyList());
  }

  /**
   * Get the list of header values for the given header name, or the given
   * default list of values if the header is not present.
   *
   * @param name the header name
   * @param defaultValue the fallback list if header is not present
   * @return the list of header values, or a default list of values
   */
  public List<String> getOrDefault(String name, List<String> defaultValue) {
    List<String> values = get(name);
    return values != null ? values : defaultValue;
  }

  /**
   * Set the list of acceptable {@linkplain MediaType media types}, as specified
   * by the {@code Accept} header.
   */
  public void setAccept(Collection<MediaType> acceptableMediaTypes) {
    setAccept(MediaType.toString(acceptableMediaTypes));
  }

  /**
   * Set the acceptable {@linkplain MediaType media type}, as specified
   * by the {@code Accept} header.
   *
   * @param acceptableMediaType the acceptable media type
   * @throws NullPointerException if acceptableMediaType is {@code null}
   */
  public void setAccept(MediaType acceptableMediaType) {
    setAccept(acceptableMediaType.toString());
  }

  /**
   * Set the acceptable media type as a string value, as specified
   * by the {@code Accept} header.
   *
   * @param acceptableMediaType the acceptable media type as a string
   */
  public void setAccept(String acceptableMediaType) {
    setHeader(ACCEPT, acceptableMediaType);
  }

  /**
   * Return the list of acceptable {@linkplain MediaType media types}, as
   * specified by the {@code Accept} header.
   * <p>
   * Returns an empty list when the acceptable media types are unspecified.
   */
  @Unmodifiable
  public List<MediaType> getAccept() {
    return MediaType.parseMediaTypes(get(ACCEPT));
  }

  /**
   * Set the acceptable language ranges, as specified by the
   * {@literal Accept-Language} header.
   */
  public void setAcceptLanguage(Collection<Locale.LanguageRange> languages) {
    Assert.notNull(languages, "LanguageRange List is required");

    DecimalFormat decimal = new DecimalFormat("0.0", DECIMAL_FORMAT_SYMBOLS);
    List<String> values = languages.stream()
            .map(range -> range.getWeight() == Locale.LanguageRange.MAX_WEIGHT ?
                    range.getRange() :
                    range.getRange() + ";q=" + decimal.format(range.getWeight()))
            .toList();

    setOrRemove(ACCEPT_LANGUAGE, toCommaDelimitedString(values));
  }

  /**
   * Return the language ranges from the {@literal "Accept-Language"} header.
   * <p>
   * If you only need sorted, preferred locales only use
   * {@link #getAcceptLanguageAsLocales()} or if you need to filter based on a
   * list of supported locales you can pass the returned list to
   * {@link Locale#filter(List, Collection)}.
   *
   * @throws IllegalArgumentException if the value cannot be converted to a language range
   */
  public List<Locale.LanguageRange> getAcceptLanguage() {
    String value = getFirst(ACCEPT_LANGUAGE);
    if (StringUtils.hasText(value)) {
      try {
        return Locale.LanguageRange.parse(value);
      }
      catch (IllegalArgumentException ignored) {
        @Nullable String[] tokens = StringUtils.tokenizeToStringArray(value, ",");
        for (int i = 0; i < tokens.length; i++) {
          tokens[i] = StringUtils.trimTrailingCharacter(tokens[i], ';');
        }
        value = StringUtils.arrayToCommaDelimitedString(tokens);
        return Locale.LanguageRange.parse(value);
      }
    }
    return Collections.emptyList();
  }

  /**
   * Variant of {@link #setAcceptLanguage(Collection)} using {@link Locale}'s.
   */
  public void setAcceptLanguageAsLocales(Collection<Locale> locales) {
    setAcceptLanguage(locales.stream()
            .map(locale -> new Locale.LanguageRange(locale.toLanguageTag()))
            .collect(Collectors.toList()));
  }

  /**
   * A variant of {@link #getAcceptLanguage()} that converts each
   * {@link java.util.Locale.LanguageRange} to a {@link Locale}.
   *
   * @return the locales or an empty list
   * @throws IllegalArgumentException if the value cannot be converted to a locale
   */
  public List<Locale> getAcceptLanguageAsLocales() {
    List<Locale.LanguageRange> ranges = getAcceptLanguage();
    if (ranges.isEmpty()) {
      return Collections.emptyList();
    }

    ArrayList<Locale> locales = new ArrayList<>(ranges.size());
    for (Locale.LanguageRange range : ranges) {
      if (!range.getRange().startsWith("*")) {
        locales.add(Locale.forLanguageTag(range.getRange()));
      }
    }
    return locales;
  }

  /**
   * Set the list of acceptable {@linkplain MediaType media types} for
   * {@code PATCH} methods, as specified by the {@code Accept-Patch} header.
   *
   */
  public void setAcceptPatch(Collection<MediaType> mediaTypes) {
    setHeader(ACCEPT_PATCH, MediaType.toString(mediaTypes));
  }

  /**
   * Set the acceptable media types for QUERY methods, as specified by
   * the {@code Accept-Query} header.
   *
   * @param mediaTypes the acceptable media types
   */
  public void setAcceptQuery(Collection<MediaType> mediaTypes) {
    setHeader(ACCEPT_QUERY, MediaType.toString(mediaTypes));
  }

  /**
   * Return the acceptable media types for QUERY methods, as specified by
   * the {@code Accept-Query} header.
   * <p>Returns an empty list when the acceptable media types are unspecified.
   *
   * @return the acceptable media types
   */
  public List<MediaType> getAcceptQuery() {
    return MediaType.parseMediaTypes(get(ACCEPT_QUERY));
  }

  /**
   * Return the list of acceptable {@linkplain MediaType media types} for
   * {@code PATCH} methods, as specified by the {@code Accept-Patch} header.
   * <p>Returns an empty list when the acceptable media types are unspecified.
   *
   */
  public List<MediaType> getAcceptPatch() {
    return MediaType.parseMediaTypes(get(ACCEPT_PATCH));
  }

  /**
   * Set the (new) value of the {@code Access-Control-Allow-Credentials} response
   * header.
   */
  public void setAccessControlAllowCredentials(boolean allowCredentials) {
    setHeader(ACCESS_CONTROL_ALLOW_CREDENTIALS, Boolean.toString(allowCredentials));
  }

  /**
   * Return the value of the {@code Access-Control-Allow-Credentials} response
   * header.
   */
  public boolean getAccessControlAllowCredentials() {
    return Boolean.parseBoolean(getFirst(ACCESS_CONTROL_ALLOW_CREDENTIALS));
  }

  /**
   * Set the (new) value of the {@code Access-Control-Allow-Headers} response
   * header.
   */
  public void setAccessControlAllowHeaders(@Nullable Collection<String> allowedHeaders) {
    setOrRemove(ACCESS_CONTROL_ALLOW_HEADERS, toCommaDelimitedString(allowedHeaders));
  }

  /**
   * Return the value of the {@code Access-Control-Allow-Headers} response header.
   */
  public List<String> getAccessControlAllowHeaders() {
    return getValuesAsList(ACCESS_CONTROL_ALLOW_HEADERS);
  }

  /**
   * Set the (new) value of the {@code Access-Control-Allow-Methods} response
   * header.
   */
  public void setAccessControlAllowMethods(@Nullable Collection<?> allowedMethods) {
    setOrRemove(ACCESS_CONTROL_ALLOW_METHODS, toCommaDelimitedString(allowedMethods));
  }

  /**
   * Return the value of the {@code Access-Control-Allow-Methods} response header.
   */
  public List<HttpMethod> getAccessControlAllowMethods() {
    ArrayList<HttpMethod> result = new ArrayList<>();
    String value = getFirst(ACCESS_CONTROL_ALLOW_METHODS);
    if (value != null) {
      String[] tokens = StringUtils.tokenizeToStringArray(value, ",");
      for (String token : tokens) {
        result.add(HttpMethod.valueOf(token));
      }
    }
    return result;
  }

  /**
   * Set the (new) value of the {@code Access-Control-Allow-Origin} response
   * header.
   */
  public void setAccessControlAllowOrigin(@Nullable String allowedOrigin) {
    setOrRemove(ACCESS_CONTROL_ALLOW_ORIGIN, allowedOrigin);
  }

  /**
   * Return the value of the {@code Access-Control-Allow-Origin} response header.
   */
  public @Nullable String getAccessControlAllowOrigin() {
    return getFieldValues(ACCESS_CONTROL_ALLOW_ORIGIN);
  }

  /**
   * Set the (new) value of the {@code Access-Control-Expose-Headers} response
   * header.
   */
  public void setAccessControlExposeHeaders(@Nullable Collection<String> exposedHeaders) {
    setOrRemove(ACCESS_CONTROL_EXPOSE_HEADERS, toCommaDelimitedString(exposedHeaders));
  }

  /**
   * Return the value of the {@code Access-Control-Expose-Headers} response
   * header.
   */
  public List<String> getAccessControlExposeHeaders() {
    return getValuesAsList(ACCESS_CONTROL_EXPOSE_HEADERS);
  }

  /**
   * Set the (new) value of the {@code Access-Control-Max-Age} response header.
   */
  public void setAccessControlMaxAge(Duration maxAge) {
    setHeader(ACCESS_CONTROL_MAX_AGE, Long.toString(maxAge.getSeconds()));
  }

  /**
   * Set the (new) value of the {@code Access-Control-Max-Age} response header.
   */
  public void setAccessControlMaxAge(long maxAge) {
    setHeader(ACCESS_CONTROL_MAX_AGE, Long.toString(maxAge));
  }

  /**
   * Return the value of the {@code Access-Control-Max-Age} response header.
   * <p>
   * Returns -1 when the max age is unknown.
   */
  public long getAccessControlMaxAge() {
    String value = getFirst(ACCESS_CONTROL_MAX_AGE);
    return (value != null ? Long.parseLong(value) : -1);
  }

  /**
   * Set the (new) value of the {@code Access-Control-Request-Headers} request
   * header.
   */
  public void setAccessControlRequestHeaders(@Nullable Collection<String> requestHeaders) {
    setOrRemove(ACCESS_CONTROL_REQUEST_HEADERS, toCommaDelimitedString(requestHeaders));
  }

  /**
   * Return the value of the {@code Access-Control-Request-Headers} request
   * header.
   */
  public List<String> getAccessControlRequestHeaders() {
    return getValuesAsList(ACCESS_CONTROL_REQUEST_HEADERS);
  }

  /**
   * Set the (new) value of the {@code Access-Control-Request-Method} request
   * header.
   */
  public void setAccessControlRequestMethod(@Nullable HttpMethod requestMethod) {
    setOrRemove(ACCESS_CONTROL_REQUEST_METHOD, requestMethod != null ? requestMethod.name() : null);
  }

  /**
   * Return the value of the {@code Access-Control-Request-Method} request header.
   */
  public @Nullable HttpMethod getAccessControlRequestMethod() {
    String first = getFirst(ACCESS_CONTROL_REQUEST_METHOD);
    if (StringUtils.isEmpty(first)) {
      return null;
    }
    return HttpMethod.valueOf(first);
  }

  /**
   * Set the list of acceptable {@linkplain Charset charsets}, as specified by the
   * {@code Accept-Charset} header.
   */
  public void setAcceptCharset(Collection<Charset> acceptableCharsets) {
    StringJoiner joiner = new StringJoiner(", ");
    for (Charset charset : acceptableCharsets) {
      joiner.add(charset.name().toLowerCase(Locale.ROOT));
    }
    setHeader(ACCEPT_CHARSET, joiner.toString());
  }

  /**
   * Return the list of acceptable {@linkplain Charset charsets}, as specified by
   * the {@code Accept-Charset} header.
   */
  public List<Charset> getAcceptCharset() {
    String value = getFirst(ACCEPT_CHARSET);
    if (value != null) {
      String[] tokens = StringUtils.tokenizeToStringArray(value, ",");
      ArrayList<Charset> result = new ArrayList<>(tokens.length);
      for (String token : tokens) {
        int paramIdx = token.indexOf(';');
        String charsetName;
        if (paramIdx == -1) {
          charsetName = token;
        }
        else {
          charsetName = token.substring(0, paramIdx);
        }
        if (!charsetName.equals("*")) {
          result.add(Charset.forName(charsetName));
        }
      }
      return result;
    }
    else {
      return Collections.emptyList();
    }
  }

  /**
   * Set the set of allowed {@link HttpMethod HTTP methods}, as specified by
   * the {@code Allow} header.
   */
  public void setAllow(Collection<HttpMethod> allowedMethods) {
    setHeader(ALLOW, StringUtils.collectionToCommaDelimitedString(allowedMethods)); // special case
  }

  /**
   * Set the set of allowed {@link HttpMethod HTTP methods}, as specified by
   * the {@code Allow} header.
   */
  public void setAllow(HttpMethod... allowedMethods) {
    setHeader(ALLOW, StringUtils.arrayToCommaDelimitedString(allowedMethods)); // special case
  }

  /**
   * Set the set of allowed {@link HttpMethod HTTP methods}, as specified by
   * the {@code Allow} header.
   */
  public void setAllow(String... allowedMethods) {
    setHeader(ALLOW, StringUtils.arrayToCommaDelimitedString(allowedMethods)); // special case
  }

  /**
   * Return the set of allowed {@link HttpMethod HTTP methods}, as specified by
   * the {@code Allow} header.
   * <p>
   * Returns an empty set when the allowed methods are unspecified.
   */
  public Set<HttpMethod> getAllow() {
    String value = getFirst(ALLOW);
    if (StringUtils.isNotEmpty(value)) {
      String[] tokens = StringUtils.tokenizeToStringArray(value, ",");
      var result = CollectionUtils.<HttpMethod>newLinkedHashSet(tokens.length);
      for (String token : tokens) {
        HttpMethod method = HttpMethod.resolve(token);
        if (method != null) {
          result.add(method);
        }
      }
      return result;
    }
    return Collections.emptySet();
  }

  /**
   * Set the value of the {@linkplain #AUTHORIZATION Authorization} header to
   * Basic Authentication
   *
   * @param encodedCredentials the encoded credentials
   * @throws IllegalArgumentException if supplied credentials string is {@code null} or blank
   * @see <a href="https://tools.ietf.org/html/rfc7617">RFC 7617</a>
   */
  public void setBasicAuth(String encodedCredentials) {
    Assert.hasText(encodedCredentials, "'encodedCredentials' must not be null or blank");
    setHeader(AUTHORIZATION, "Basic " + encodedCredentials);
  }

  /**
   * Set the value of the {@linkplain #AUTHORIZATION Authorization} header to
   * Basic Authentication based on the given username and password.
   * <p>Note that this method only supports characters in the
   * {@link StandardCharsets#ISO_8859_1 ISO-8859-1} character set.
   *
   * @param username the username
   * @param password the password
   * @throws IllegalArgumentException if either {@code user} or
   * {@code password} contain characters that cannot be encoded to ISO-8859-1
   * @see #setBasicAuth(String)
   * @see #setBasicAuth(String, String, Charset)
   * @see #encodeBasicAuth(String, String, Charset)
   * @see <a href="https://tools.ietf.org/html/rfc7617">RFC 7617</a>
   */
  public void setBasicAuth(String username, String password) {
    setBasicAuth(username, password, null);
  }

  /**
   * Set the value of the {@linkplain #AUTHORIZATION Authorization} header to
   * Basic Authentication based on the given username and password.
   *
   * @param username the username
   * @param password the password
   * @param charset the charset to use to convert the credentials into an octet
   * sequence. Defaults to {@linkplain StandardCharsets#ISO_8859_1 ISO-8859-1}.
   * @throws IllegalArgumentException if {@code username} or {@code password}
   * contains characters that cannot be encoded to the given charset
   * @see #setBasicAuth(String)
   * @see #setBasicAuth(String, String)
   * @see #encodeBasicAuth(String, String, Charset)
   * @see <a href="https://tools.ietf.org/html/rfc7617">RFC 7617</a>
   */
  public void setBasicAuth(String username, String password, @Nullable Charset charset) {
    setBasicAuth(encodeBasicAuth(username, password, charset));
  }

  /**
   * Set the value of the {@linkplain #AUTHORIZATION Authorization} header to
   * the given Bearer token.
   *
   * @param token the Base64 encoded token
   * @see <a href="https://tools.ietf.org/html/rfc6750">RFC 6750</a>
   */
  public void setBearerAuth(String token) {
    setHeader(AUTHORIZATION, "Bearer " + token);
  }

  /**
   * Set a configured {@link CacheControl} instance as the new value of the
   * {@code Cache-Control} header.
   */
  public void setCacheControl(CacheControl cacheControl) {
    setCacheControl(cacheControl.getHeaderValue());
  }

  /**
   * Set the (new) value of the {@code Cache-Control} header.
   */
  public void setCacheControl(@Nullable String cacheControl) {
    setOrRemove(CACHE_CONTROL, cacheControl);
  }

  /**
   * Return the value of the {@code Cache-Control} header.
   */
  public @Nullable String getCacheControl() {
    return getFieldValues(CACHE_CONTROL);
  }

  /**
   * Set the (new) value of the {@code Connection} header.
   */
  public void setConnection(@Nullable String connection) {
    setOrRemove(CONNECTION, connection);
  }

  /**
   * Set the (new) value of the {@code Connection} header.
   */
  public void setConnection(@Nullable Collection<String> connection) {
    setConnection(toCommaDelimitedString(connection));
  }

  /**
   * Return the value of the {@code Connection} header.
   */
  public List<String> getConnection() {
    return getValuesAsList(CONNECTION);
  }

  /**
   * Set the {@code Content-Disposition} header when creating a
   * {@code "multipart/form-data"} request.
   * <p>
   * Applications typically would not set this header directly but rather prepare
   * a {@code MultiValueMap<String, Object>}, containing an Object or a
   * Resource for each part, and then pass that to the
   * {@code RestTemplate} or {@code WebClient}.
   *
   * @param name the control name
   * @param filename the filename (may be {@code null})
   * @see #getContentDisposition()
   */
  public void setContentDispositionFormData(String name, @Nullable String filename) {
    Assert.notNull(name, "Name is required");
    ContentDisposition.Builder disposition = ContentDisposition.builder("form-data").name(name);
    if (filename != null) {
      disposition.filename(filename);
    }
    setContentDisposition(disposition.build());
  }

  /**
   * Set the {@literal Content-Disposition} header.
   * <p>
   * This could be used on a response to indicate if the content is expected to be
   * displayed inline in the browser or as an attachment to be saved locally.
   * <p>
   * It can also be used for a {@code "multipart/form-data"} request. For more
   * details see notes on {@link #setContentDispositionFormData}.
   *
   * @see #getContentDisposition()
   */
  public void setContentDisposition(ContentDisposition contentDisposition) {
    setHeader(CONTENT_DISPOSITION, contentDisposition.toString());
  }

  /**
   * Set the {@literal Content-Disposition} header.
   * <p>
   * This could be used on a response to indicate if the content is expected to be
   * displayed inline in the browser or as an attachment to be saved locally.
   * <p>
   * It can also be used for a {@code "multipart/form-data"} request. For more
   * details see notes on {@link #setContentDispositionFormData}.
   *
   * @see #getContentDisposition()
   */
  public void setContentDisposition(@Nullable String contentDisposition) {
    setOrRemove(CONTENT_DISPOSITION, contentDisposition);
  }

  /**
   * Return a parsed representation of the {@literal Content-Disposition} header.
   *
   * @see #setContentDisposition(ContentDisposition)
   */
  public ContentDisposition getContentDisposition() {
    String contentDisposition = getFirst(CONTENT_DISPOSITION);
    return contentDisposition != null
            ? ContentDisposition.parse(contentDisposition)
            : ContentDisposition.empty();
  }

  /**
   * Set the {@link Locale} of the content language, as specified by the
   * {@literal Content-Language} header.
   * <p>
   * Use {@code put(CONTENT_LANGUAGE, list)} if you need to set multiple content
   * languages.
   * </p>
   */
  public void setContentLanguage(@Nullable Locale locale) {
    setOrRemove(CONTENT_LANGUAGE, locale != null ? locale.toLanguageTag() : null);
  }

  /**
   * Return the first {@link Locale} of the content languages, as specified by the
   * {@literal Content-Language} header.
   * <p>
   * Returns {@code null} when the content language is unknown.
   * <p>
   * Use {@code getValuesAsList(CONTENT_LANGUAGE)} if you need to get multiple
   * content languages.
   * </p>
   */
  public @Nullable Locale getContentLanguage() {
    return getValuesAsList(CONTENT_LANGUAGE)
            .stream()
            .findFirst()
            .map(Locale::forLanguageTag)
            .orElse(null);
  }

  /**
   * Set the length of the body in bytes, as specified by the
   * {@code Content-Length} header.
   */
  public void setContentLength(long contentLength) {
    if (contentLength < 0) {
      throw new IllegalArgumentException("Content-Length must be a non-negative number");
    }
    setHeader(CONTENT_LENGTH, Long.toString(contentLength));
  }

  /**
   * Return the length of the body in bytes, as specified by the
   * {@code Content-Length} header.
   * <p>
   * Returns -1 when the content-length is unknown.
   */
  public long getContentLength() {
    String value = getFirst(CONTENT_LENGTH);
    return value != null ? Long.parseLong(value) : -1;
  }

  /**
   * Set the {@linkplain MediaType media type} of the body, as specified by the
   * {@code Content-Type} header.
   */
  public void setContentType(@Nullable MediaType mediaType) {
    if (mediaType != null) {
      Assert.isTrue(!mediaType.isWildcardType(), "Content-Type cannot contain wildcard type '*'");
      Assert.isTrue(!mediaType.isWildcardSubtype(), "Content-Type cannot contain wildcard subtype '*'");
      setHeader(CONTENT_TYPE, mediaType.toString());
    }
    else {
      remove(CONTENT_TYPE);
    }
  }

  /**
   * Set the {@linkplain MediaType media type} of the body, as specified by the
   * {@code Content-Type} header.
   *
   */
  public void setContentType(@Nullable String mediaType) {
    setOrRemove(CONTENT_TYPE, mediaType);
  }

  /**
   * Return the {@linkplain MediaType media type} of the body, as specified by the
   * {@code Content-Type} header.
   * <p>
   * Returns {@code null} when the {@code Content-Type} header is not set.
   *
   * @throws InvalidMediaTypeException if the media type value cannot be parsed
   */
  public @Nullable MediaType getContentType() throws InvalidMediaTypeException {
    String value = getFirst(CONTENT_TYPE);
    return StringUtils.isNotEmpty(value) ? MediaType.parseMediaType(value) : null;
  }

  /**
   * Return the {@code Content-Type} header value as a string, if any.
   *
   * @return the content type as a string, or {@code null} if not defined
   * @see HttpHeaders#getContentType()
   */
  public @Nullable String getContentTypeAsString() {
    return getFirst(HttpHeaders.CONTENT_TYPE);
  }

  /**
   * Set the date and time at which the message was created, as specified by the
   * {@code Date} header.
   */
  public void setDate(ZonedDateTime date) {
    setZonedDateTime(DATE, date);
  }

  /**
   * Set the date and time at which the message was created, as specified by the
   * {@code Date} header.
   */
  public void setDate(Instant date) {
    setInstant(DATE, date);
  }

  /**
   * Set the date and time at which the message was created, as specified by the
   * {@code Date} header.
   * <p>
   * The date should be specified as the number of milliseconds since January 1,
   * 1970 GMT.
   */
  public void setDate(long date) {
    setDate(DATE, date);
  }

  /**
   * Return the date and time at which the message was created, as specified by
   * the {@code Date} header.
   * <p>
   * The date is returned as the number of milliseconds since January 1, 1970 GMT.
   * Returns -1 when the date is unknown.
   *
   * @throws IllegalArgumentException if the value cannot be converted to a date
   */
  public long getDate() {
    return getFirstDate(DATE);
  }

  /**
   * Set the (new) entity tag of the body, as specified by the {@code ETag}
   * header.
   */
  public void setETag(@Nullable String tag) {
    if (tag != null) {
      setHeader(ETAG, ETag.quoteETagIfNecessary(tag));
    }
    else {
      remove(ETAG);
    }
  }

  /**
   * Return the entity tag of the body, as specified by the {@code ETag} header.
   */
  public @Nullable String getETag() {
    return getFirst(ETAG);
  }

  /**
   * Set the duration after which the message is no longer valid, as specified by
   * the {@code Expires} header.
   */
  public void setExpires(ZonedDateTime expires) {
    setZonedDateTime(EXPIRES, expires);
  }

  /**
   * Set the date and time at which the message is no longer valid, as specified
   * by the {@code Expires} header.
   */
  public void setExpires(Instant expires) {
    setInstant(EXPIRES, expires);
  }

  /**
   * Set the date and time at which the message is no longer valid, as specified
   * by the {@code Expires} header.
   * <p>
   * The date should be specified as the number of milliseconds since January 1,
   * 1970 GMT.
   */
  public void setExpires(long expires) {
    setDate(EXPIRES, expires);
  }

  /**
   * Return the date and time at which the message is no longer valid, as
   * specified by the {@code Expires} header.
   * <p>
   * The date is returned as the number of milliseconds since January 1, 1970 GMT.
   * Returns -1 when the date is unknown.
   *
   * @see #getFirstZonedDateTime(String)
   */
  public long getExpires() {
    return getFirstDate(EXPIRES, false);
  }

  /**
   * Set the (new) value of the {@code Host} header.
   * <p>
   * If the given {@linkplain InetSocketAddress#getPort() port} is {@code 0}, the
   * host header will only contain the
   * {@linkplain InetSocketAddress#getHostString() host name}.
   */
  public void setHost(@Nullable InetSocketAddress host) {
    if (host != null) {
      String value = host.getHostString();
      int port = host.getPort();
      if (port != 0) {
        value = value + ':' + port;
      }
      setOrRemove(HOST, value);
    }
    else {
      remove(HOST);
    }
  }

  /**
   * Return the value of the {@code Host} header, if available.
   * <p>
   * If the header value does not contain a port, the
   * {@linkplain InetSocketAddress#getPort() port} in the returned address will be
   * {@code 0}.
   */
  public @Nullable InetSocketAddress getHost() {
    String value = getFirst(HOST);
    if (value == null) {
      return null;
    }

    String host = null;
    int port = 0;
    int separator = StringUtils.matchesFirst(value, '[')
            ? value.indexOf(':', value.indexOf(']'))
            : value.lastIndexOf(':');
    if (separator != -1) {
      host = value.substring(0, separator);
      String portString = value.substring(separator + 1);
      try {
        port = Integer.parseInt(portString);
      }
      catch (NumberFormatException ex) {
        // ignore
      }
    }

    if (host == null) {
      host = value;
    }
    return InetSocketAddress.createUnresolved(host, port);
  }

  /**
   * Set the (new) value of the {@code If-Match} header.
   */
  public void setIfMatch(@Nullable String ifMatch) {
    setOrRemove(IF_MATCH, ifMatch);
  }

  /**
   * Set the (new) value of the {@code If-Match} header.
   */
  public void setIfMatch(@Nullable Collection<String> ifMatchList) {
    setOrRemove(IF_MATCH, toCommaDelimitedString(ifMatchList));
  }

  /**
   * Return the value of the {@code If-Match} header.
   */
  public List<String> getIfMatch() {
    return getETagValuesAsList(IF_MATCH);
  }

  /**
   * Set the time the resource was last changed, as specified by the
   * {@code Last-Modified} header.
   */
  public void setIfModifiedSince(ZonedDateTime ifModifiedSince) {
    setZonedDateTime(IF_MODIFIED_SINCE, ifModifiedSince.withZoneSameInstant(GMT));
  }

  /**
   * Set the time the resource was last changed, as specified by the
   * {@code Last-Modified} header.
   */
  public void setIfModifiedSince(Instant ifModifiedSince) {
    setInstant(IF_MODIFIED_SINCE, ifModifiedSince);
  }

  /**
   * Set the (new) value of the {@code If-Modified-Since} header.
   * <p>
   * The date should be specified as the number of milliseconds since January 1,
   * 1970 GMT.
   */
  public void setIfModifiedSince(long ifModifiedSince) {
    setDate(IF_MODIFIED_SINCE, ifModifiedSince);
  }

  /**
   * Return the value of the {@code If-Modified-Since} header.
   * <p>
   * The date is returned as the number of milliseconds since January 1, 1970 GMT.
   * Returns -1 when the date is unknown.
   *
   * @see #getFirstZonedDateTime(String)
   */
  public long getIfModifiedSince() {
    return getFirstDate(IF_MODIFIED_SINCE, false);
  }

  /**
   * Set the (new) value of the {@code If-None-Match} header.
   */
  public void setIfNoneMatch(@Nullable String ifNoneMatch) {
    setOrRemove(IF_NONE_MATCH, ifNoneMatch);
  }

  /**
   * Set the (new) values of the {@code If-None-Match} header.
   */
  public void setIfNoneMatch(Collection<String> ifNoneMatchList) {
    setOrRemove(IF_NONE_MATCH, toCommaDelimitedString(ifNoneMatchList));
  }

  /**
   * Return the value of the {@code If-None-Match} header.
   */
  public List<String> getIfNoneMatch() {
    return getETagValuesAsList(IF_NONE_MATCH);
  }

  /**
   * Set the time the resource was last changed, as specified by the
   * {@code Last-Modified} header.
   */
  public void setIfUnmodifiedSince(ZonedDateTime ifUnmodifiedSince) {
    setZonedDateTime(IF_UNMODIFIED_SINCE, ifUnmodifiedSince.withZoneSameInstant(GMT));
  }

  /**
   * Set the time the resource was last changed, as specified by the
   * {@code Last-Modified} header.
   */
  public void setIfUnmodifiedSince(Instant ifUnmodifiedSince) {
    setInstant(IF_UNMODIFIED_SINCE, ifUnmodifiedSince);
  }

  /**
   * Set the (new) value of the {@code If-Unmodified-Since} header.
   * <p>
   * The date should be specified as the number of milliseconds since January 1,
   * 1970 GMT.
   */
  public void setIfUnmodifiedSince(long ifUnmodifiedSince) {
    setDate(IF_UNMODIFIED_SINCE, ifUnmodifiedSince);
  }

  /**
   * Return the value of the {@code If-Unmodified-Since} header.
   * <p>
   * The date is returned as the number of milliseconds since January 1, 1970 GMT.
   * Returns -1 when the date is unknown.
   *
   * @see #getFirstZonedDateTime(String)
   */
  public long getIfUnmodifiedSince() {
    return getFirstDate(IF_UNMODIFIED_SINCE, false);
  }

  /**
   * Set the time the resource was last changed, as specified by the
   * {@code Last-Modified} header.
   */
  public void setLastModified(ZonedDateTime lastModified) {
    setZonedDateTime(LAST_MODIFIED, lastModified.withZoneSameInstant(GMT));
  }

  /**
   * Set the time the resource was last changed, as specified by the
   * {@code Last-Modified} header.
   */
  public void setLastModified(Instant lastModified) {
    setInstant(LAST_MODIFIED, lastModified);
  }

  /**
   * Set the time the resource was last changed, as specified by the
   * {@code Last-Modified} header.
   * <p>
   * The date should be specified as the number of milliseconds since January 1,
   * 1970 GMT.
   */
  public void setLastModified(long lastModified) {
    setDate(LAST_MODIFIED, lastModified);
  }

  /**
   * Return the time the resource was last changed, as specified by the
   * {@code Last-Modified} header.
   * <p>
   * The date is returned as the number of milliseconds since January 1, 1970 GMT.
   * Returns -1 when the date is unknown.
   *
   * @see #getFirstZonedDateTime(String)
   */
  public long getLastModified() {
    return getFirstDate(LAST_MODIFIED, false);
  }

  /**
   * Set the (new) location of a resource, as specified by the {@code Location}
   * header.
   */
  public void setLocation(@Nullable URI location) {
    setOrRemove(LOCATION, location != null ? location.toASCIIString() : null);
  }

  /**
   * Set the (new) location of a resource, as specified by the {@code Location}
   * header.
   *
   */
  public void setLocation(@Nullable String location) {
    setOrRemove(LOCATION, location);
  }

  /**
   * Return the (new) location of a resource as specified by the {@code Location}
   * header.
   * <p>
   * Returns {@code null} when the location is unknown.
   */
  public @Nullable URI getLocation() {
    String value = getFirst(LOCATION);
    return value != null ? URI.create(value) : null;
  }

  /**
   * Set the (new) value of the {@code Origin} header.
   */
  public void setOrigin(@Nullable String origin) {
    setOrRemove(ORIGIN, origin);
  }

  /**
   * Return the value of the {@code Origin} header.
   */
  public @Nullable String getOrigin() {
    return getFirst(ORIGIN);
  }

  /**
   * Set the (new) value of the {@code Pragma} header.
   */
  public void setPragma(@Nullable String pragma) {
    setOrRemove(PRAGMA, pragma);
  }

  /**
   * Return the value of the {@code Pragma} header.
   */
  public @Nullable String getPragma() {
    return getFirst(PRAGMA);
  }

  /**
   * Sets the (new) value of the {@code Range} header.
   */
  public void setRange(Collection<HttpRange> ranges) {
    String value = HttpRange.toString(ranges);
    setHeader(RANGE, value);
  }

  /**
   * Return the value of the {@code Range} header.
   * <p>Returns an empty list when the range is unknown.
   * <p>This ignores any {@code If-Range} header, see
   * {@link HttpRange#resolveRanges(HttpHeaders, HttpHeaders)}.
   */
  public List<HttpRange> getRange() {
    String value = getFirst(RANGE);
    return HttpRange.parseRanges(value);
  }

  /**
   * Set the (new) value of the {@code Upgrade} header.
   */
  public void setUpgrade(@Nullable String upgrade) {
    setOrRemove(UPGRADE, upgrade);
  }

  /**
   * Return the value of the {@code Upgrade} header.
   */
  public @Nullable String getUpgrade() {
    return getFirst(UPGRADE);
  }

  /**
   * Set the request header names (e.g. "Accept-Language") for which the response
   * is subject to content negotiation and variances based on the value of those
   * request headers.
   *
   * @param vary the request header names
   */
  public void setVary(@Nullable Collection<String> vary) {
    setOrRemove(VARY, toCommaDelimitedString(vary));
  }

  /**
   * Set the request header names (e.g. "Accept-Language") for which the response
   * is subject to content negotiation and variances based on the value of those
   * request headers.
   *
   * @param vary the request header names
   */
  public void setVary(String @Nullable ... vary) {
    setOrRemove(VARY, vary == null ? null : toCommaDelimitedString(Arrays.asList(vary)));
  }

  /**
   * Return the request header names subject to content negotiation.
   */
  public List<String> getVary() {
    return getValuesAsList(VARY);
  }

  /**
   * Set the given date under the given header name after formatting it as a
   * string using the RFC-1123 date-time formatter. The equivalent of
   * {@link #setOrRemove(String, String)} but for date headers.
   */
  public void setZonedDateTime(String headerName, ZonedDateTime date) {
    setHeader(headerName, DATE_FORMATTER.format(date));
  }

  /**
   * Set the given date under the given header name after formatting it as a
   * string using the RFC-1123 date-time formatter. The equivalent of
   * {@link #setOrRemove(String, String)} but for date headers.
   */
  public void setInstant(String headerName, Instant date) {
    setZonedDateTime(headerName, date.atZone(GMT));
  }

  /**
   * Set the given date under the given header name after formatting it as a
   * string using the RFC-1123 date-time formatter. The equivalent of
   * {@link #setOrRemove(String, String)} but for date headers.
   *
   * @see #setZonedDateTime(String, ZonedDateTime)
   */
  public void setDate(String headerName, long date) {
    setInstant(headerName, Instant.ofEpochMilli(date));
  }

  /**
   * Parse the first header value for the given header name as a date, return -1
   * if there is no value, or raise {@link IllegalArgumentException} if the value
   * cannot be parsed as a date.
   *
   * @param headerName the header name
   * @return the parsed date header, or -1 if none
   * @see #getFirstZonedDateTime(String)
   */
  public long getFirstDate(String headerName) {
    return getFirstDate(headerName, true);
  }

  /**
   * Parse the first header value for the given header name as a date, return -1
   * if there is no value or also in case of an invalid value (if
   * {@code rejectInvalid=false}), or raise {@link IllegalArgumentException} if
   * the value cannot be parsed as a date.
   *
   * @param headerName the header name
   * @param rejectInvalid whether to reject invalid values with an
   * {@link IllegalArgumentException} ({@code true}) or rather return
   * -1 in that case ({@code false})
   * @return the parsed date header, or -1 if none (or invalid)
   * @see #getFirstZonedDateTime(String, boolean)
   */
  public long getFirstDate(String headerName, boolean rejectInvalid) {
    ZonedDateTime zonedDateTime = getFirstZonedDateTime(headerName, rejectInvalid);
    return (zonedDateTime != null ? zonedDateTime.toInstant().toEpochMilli() : -1);
  }

  /**
   * Parse the first header value for the given header name as a date, return
   * {@code null} if there is no value, or raise {@link IllegalArgumentException}
   * if the value cannot be parsed as a date.
   *
   * @param headerName the header name
   * @return the parsed date header, or {@code null} if none
   */
  public @Nullable ZonedDateTime getFirstZonedDateTime(String headerName) {
    return getFirstZonedDateTime(headerName, true);
  }

  /**
   * Parse the first header value for the given header name as a date, return
   * {@code null} if there is no value or also in case of an invalid value (if
   * {@code rejectInvalid=false}), or raise {@link IllegalArgumentException} if
   * the value cannot be parsed as a date.
   *
   * @param headerName the header name
   * @param rejectInvalid whether to reject invalid values with an
   * {@link IllegalArgumentException} ({@code true}) or rather return
   * {@code null} in that case ({@code false})
   * @return the parsed date header, or {@code null} if none (or invalid)
   */
  public @Nullable ZonedDateTime getFirstZonedDateTime(String headerName, boolean rejectInvalid) {
    String headerValue = getFirst(headerName);
    if (headerValue == null) {
      // No header value sent at all
      return null;
    }
    if (headerValue.length() >= 3 || headerValue.startsWith("@")) {
      // Short "0" or "-1" like values are never valid HTTP date headers...
      // Let's only bother with DateTimeFormatter parsing for long enough values.

      // See https://stackoverflow.com/questions/12626699/if-modified-since-http-header-passed-by-ie9-includes-length
      int parametersIndex = headerValue.indexOf(';');
      if (parametersIndex != -1) {
        headerValue = headerValue.substring(0, parametersIndex);
      }

      for (DateTimeFormatter dateFormatter : DATE_PARSERS) {
        try {
          return ZonedDateTime.parse(headerValue, dateFormatter);
        }
        catch (DateTimeParseException ex) {
          // ignore
        }
      }
    }
    if (rejectInvalid) {
      throw new IllegalArgumentException(
              "Cannot parse date value \"%s\" for \"%s\" header".formatted(headerValue, headerName));
    }
    return null;
  }

  /**
   * Return all values of a given header name, even if this header is set multiple
   * times.
   *
   * @param headerName the header name
   * @return all associated values
   */
  public List<String> getValuesAsList(String headerName) {
    List<String> values = get(headerName);
    if (values != null) {
      ArrayList<String> result = new ArrayList<>();
      for (String value : values) {
        if (value != null) {
          result.addAll(tokenizeQuoted(value));
        }
      }
      return result;
    }
    return Collections.emptyList();
  }

  private static List<String> tokenizeQuoted(String str) {
    List<String> tokens = new ArrayList<>();
    boolean quoted = false;
    boolean trim = true;
    StringBuilder builder = new StringBuilder(str.length());
    for (int i = 0; i < str.length(); ++i) {
      char ch = str.charAt(i);
      if (ch == '"') {
        if (builder.isEmpty()) {
          quoted = true;
        }
        else if (quoted) {
          quoted = false;
          trim = false;
        }
        else {
          builder.append(ch);
        }
      }
      else if (ch == '\\' && quoted && i < str.length() - 1) {
        builder.append(str.charAt(++i));
      }
      else if (ch == ',' && !quoted) {
        addToken(builder, tokens, trim);
        builder.setLength(0);
        trim = false;
      }
      else if (quoted || (!builder.isEmpty() && trim) || !Character.isWhitespace(ch)) {
        builder.append(ch);
      }
    }
    if (!builder.isEmpty()) {
      addToken(builder, tokens, trim);
    }
    return tokens;
  }

  private static void addToken(StringBuilder builder, List<String> tokens, boolean trim) {
    String token = builder.toString();
    if (trim) {
      token = token.trim();
    }
    if (!token.isEmpty()) {
      tokens.add(token);
    }
  }

  /**
   * Remove the well-known {@code "Content-*"} HTTP headers.
   * <p>
   * Such headers should be cleared from the response if the intended body can't
   * be written due to errors.
   */
  public void clearContentHeaders() {
    remove(CONTENT_TYPE);
    remove(CONTENT_RANGE);
    remove(CONTENT_LENGTH);
    remove(CONTENT_LANGUAGE);
    remove(CONTENT_LOCATION);
    remove(CONTENT_ENCODING);
    remove(CONTENT_DISPOSITION);
  }

  /**
   * Retrieve a combined result from the field values of the ETag header.
   *
   * @param name the header name
   * @return the combined result
   * @throws IllegalArgumentException if parsing fails
   */
  @Unmodifiable
  public List<String> getETagValuesAsList(String name) {
    List<String> values = get(name);
    if (values == null) {
      return Collections.emptyList();
    }
    ArrayList<String> result = new ArrayList<>();
    for (String value : values) {
      if (value != null) {
        List<ETag> tags = ETag.parse(value);
        if (tags.isEmpty()) {
          throw new IllegalArgumentException("Could not parse header '%s' with value '%s'".formatted(name, value));
        }
        for (ETag tag : tags) {
          result.add(tag.formattedTag());
        }
      }
    }
    return result;
  }

  /**
   * Retrieve a combined result from the field values of multi-valued headers.
   *
   * @param name the header name
   * @return the combined result
   */
  public @Nullable String getFieldValues(String name) {
    return toCommaDelimitedString(get(name));
  }

  /**
   * Turn the given list of header values into a comma-delimited result.
   *
   * @param value the list of header values
   * @return a combined result with comma delimitation
   */
  protected @Nullable String toCommaDelimitedString(@Nullable Collection<? extends @Nullable Object> value) {
    if (value == null) {
      return null;
    }
    StringJoiner joiner = new StringJoiner(", ");
    for (Object val : value) {
      if (val != null) {
        joiner.add(val.toString());
      }
    }
    return joiner.toString();
  }

  /**
   * Apply a read-only {@code HttpHeaders} wrapper around this {@code httpHeaders}, if necessary.
   * <p>Also caches the parsed representations of the "Accept" and "Content-Type" headers.
   *
   * @return a read-only variant of the headers, or the original headers as-is
   */
  public HttpHeaders asReadOnly() {
    return new ReadOnlyHttpHeaders(this);
  }

  /**
   * Remove any read-only wrapper that may have been previously applied around
   * this {@code httpHeaders} via {@link #asReadOnly()}.
   *
   * @return a writable variant of the headers, or the original headers as-is
   */
  public HttpHeaders asWritable() {
    return this;
  }

  /**
   * Returns {@code true} if this HttpHeaders contains an entry for the
   * given header name.
   *
   * @param name the header name
   */
  public boolean contains(String name) {
    return get(name) != null;
  }

  /**
   * Returns {@code true} if this HttpHeaders contains the given header and
   * its list of values contains the given value.
   *
   * @param name the header name
   * @param value the value expected to be in the list of values
   */
  public boolean contains(String name, String value) {
    List<String> values = get(name);
    if (values == null) {
      return false;
    }
    return values.contains(value);
  }

  /**
   * Returns {@code true} if this HttpHeaders contains the given header and
   * its list of values contains the given value.
   *
   * @param name the header name
   * @param value the value expected to be in the list of values
   */
  public boolean contains(String name, String @Nullable ... value) {
    List<String> values = get(name);
    if (values == null || value == null) {
      return false;
    }
    for (String string : value) {
      if (!values.contains(string)) {
        return false;
      }
    }
    return true;
  }

  /**
   * Returns {@code true} if this HttpHeaders contains the given header and
   * its list of values contains the given value.
   *
   * @param name the header name
   * @param value the value expected to be in the list of values
   */
  public boolean contains(String name, @Nullable List<String> value) {
    List<String> values = get(name);
    if (values == null || value == null) {
      return false;
    }
    return values.containsAll(value);
  }

  /**
   * Returns {@code true} if this HttpHeaders contains exactly the given list
   * of values for the given header name.
   *
   * @param name the header name
   * @param values the expected list of values
   */
  public boolean hasValues(String name, List<String> values) {
    return ObjectUtils.nullSafeEquals(get(name), values);
  }

  /**
   * Set the given header value, or remove the header if {@code null}.
   * <p>If the supplied array is empty (i.e., contains no elements), the header will be set
   * with an empty list of values. This is different from passing {@code null}, which removes
   * the header entirely.
   *
   * @param name the header name
   * @param value the header value array, or {@code null} for removal
   * @return the previous value associated with the specified header name,
   * or {@code null} if there was no mapping for the name
   * @see #remove(String)
   */
  public @Nullable List<String> setOrRemove(String name, String @Nullable [] value) {
    if (value != null) {
      return setHeader(name, CollectionUtils.newArrayList(value));
    }
    else {
      return remove(name);
    }
  }

  /**
   * Set the given header value, or remove the header if {@code null}.
   * <p>If the supplied collection is empty (i.e., contains no elements), the header will be set
   * with an empty list of values. This is different from passing {@code null}, which removes
   * the header entirely.
   * <p><strong>Note:</strong> Passing an empty collection results in a header with no values,
   * which may be semantically different from removing the header depending on your use case.
   *
   * @param name the header name
   * @param value the header value collection, or {@code null} for removal
   * @return the previous value associated with the specified header name,
   * or {@code null} if there was no mapping for the name
   * @see #remove(String)
   */
  public @Nullable List<String> setOrRemove(String name, @Nullable Collection<String> value) {
    if (value != null) {
      return setHeader(name, value);
    }
    else {
      return remove(name);
    }
  }

  /**
   * Set the given header value, or remove the header if {@code null}.
   * <p>If the supplied string is empty (i.e., ""), the header will be set with an empty
   * string value. This is different from passing {@code null}, which removes the header entirely.
   *
   * @param name the header name
   * @param value the header value, or {@code null} for removal
   * @return the previous value associated with the specified header name,
   * or {@code null} if there was no mapping for the name
   * @see #remove(String)
   */
  public @Nullable List<String> setOrRemove(String name, @Nullable String value) {
    if (value != null) {
      return setHeader(name, value);
    }
    else {
      return remove(name);
    }
  }

  /**
   * Set the given header value
   *
   * @param name the header name
   * @param value the header value
   * @throws UnsupportedOperationException if adding headers is not supported
   * @see ReadOnlyHttpHeaders
   */
  public @Nullable List<String> set(String name, String value) {
    Assert.notNull(name, "name is required");
    Assert.notNull(value, "value is required");
    return setHeader(name, value);
  }

  /**
   * Set the header values for the given header name, replacing any existing values.
   *
   * @param name the header name
   * @param values the list of header values
   * @return the previous value associated with the specified header name,
   * or {@code null} if there was no mapping for the name
   * @throws UnsupportedOperationException if setting headers is not supported
   * @see ReadOnlyHttpHeaders
   */
  public @Nullable List<String> set(String name, List<String> values) {
    Assert.notNull(name, "name is required");
    Assert.notNull(values, "values is required");
    return setHeader(name, values);
  }

  /**
   * Perform an action over each header, as when iterated via
   * {@link #entries()}.
   *
   * @param action the action to be performed for each entry
   */
  public void forEach(BiConsumer<? super String, ? super List<String>> action) {
    entries().forEach(e -> action.accept(e.getKey(), e.getValue()));
  }

  /**
   * Copy all entries from the given map into this header structure.
   * <p>For each entry, the key is treated as the header name and the value
   * as a list of header values to be added.
   *
   * @param values the map of header names to header values; may be {@code null}
   */
  public void addAll(@Nullable Map<String, List<String>> values) {
    if (CollectionUtils.isNotEmpty(values)) {
      for (Map.Entry<String, List<String>> entry : values.entrySet()) {
        add(entry.getKey(), entry.getValue());
      }
    }
  }

  /**
   * Copy all entries from the given {@link HttpHeaders} into this header structure.
   * <p>For each entry, the key is treated as the header name and the value
   * as a list of header values to be added.
   *
   * @param headers the headers to copy; may be {@code null}
   */
  public void addAll(@Nullable HttpHeaders headers) {
    if (isNotEmpty(headers)) {
      for (Map.Entry<String, List<String>> entry : headers.entries()) {
        add(entry.getKey(), entry.getValue());
      }
    }
  }

  /**
   * Add all values from the given collection under the specified header name.
   *
   * @param name the header name
   * @param values the collection of header values to add; may be {@code null}
   */
  public void add(String name, @Nullable Collection<String> values) {
    if (CollectionUtils.isNotEmpty(values)) {
      for (String element : values) {
        add(name, element);
      }
    }
  }

  /**
   * Copy all entries from the given {@link HttpHeaders} into this header structure.
   * <p>For each entry, the key is treated as the header name and the value
   * as a list of header values to be set (replacing any existing values).
   *
   * @param headers the headers to copy; may be {@code null}
   */
  public void setAll(@Nullable HttpHeaders headers) {
    if (isNotEmpty(headers)) {
      for (Map.Entry<String, List<String>> entry : headers.entries()) {
        set(entry.getKey(), entry.getValue());
      }
    }
  }

  /**
   * Copy all entries from the given map into this header structure.
   * <p>For each entry, the key is treated as the header name and the value
   * as a list of header values to be set (replacing any existing values).
   *
   * @param values the map of header names to header values; may be {@code null}
   */
  public void setAll(@Nullable Map<String, List<String>> values) {
    if (CollectionUtils.isNotEmpty(values)) {
      for (Map.Entry<String, List<String>> entry : values.entrySet()) {
        set(entry.getKey(), entry.getValue());
      }
    }
  }

  /**
   * Set header values for the given header name if that header name isn't
   * already present in this HttpHeaders and return {@code null}. If the
   * header is already present, returns the associated value list instead.
   *
   * @param name the header name
   * @param values the header values to set if header is not present
   * @return the previous value or {@code null}
   */
  public @Nullable List<String> setIfAbsent(String name, List<String> values) {
    var v = get(name);
    if (v == null) {
      v = set(name, values);
    }
    return v;
  }

  /**
   * Return this HttpHeaders as a {@code Map} with the first values for each
   * header name. This method is susceptible to include multiple
   * casing variants of a given header name, see {@link #asMultiValueMap()}
   * javadoc.
   * <p>this method returns a copy of the headers
   *
   * @return a single value representation of these headers
   */
  public Map<String, String> toSingleValueMap() {
    LinkedHashMap<String, String> singleValueMap = CollectionUtils.newLinkedHashMap(size());
    for (Map.Entry<String, List<String>> entry : entries()) {
      List<String> values = entry.getValue();
      if (CollectionUtils.isNotEmpty(values)) {
        singleValueMap.put(entry.getKey(), values.get(0));
      }
    }
    return singleValueMap;
  }

  /**
   * Return this HttpHeaders as a {@link MultiValueMap}.
   * <p>The returned map is backed by this headers instance, so changes to the
   * returned map will be reflected in these headers, and vice versa.
   *
   * @return a MultiValueMap representation of these headers
   */
  public MultiValueMap<String, String> asMultiValueMap() {
    return new HeadersMultiValueMap(this);
  }

  // ---------------------------------------------------------------------
  // abstract for subclasses
  // ---------------------------------------------------------------------

  /**
   * Return the first header value for the given header name, if any.
   *
   * @param name the header name
   * @return the first header value, or {@code null} if none
   */
  public abstract @Nullable String getFirst(String name);

  /**
   * Add the given, single header value under the given name.
   *
   * @param name the header name
   * @param value the header value
   * @throws UnsupportedOperationException if adding headers is not supported
   * @see #setOrRemove(String, String)
   * @see ReadOnlyHttpHeaders
   */
  public abstract void add(String name, @Nullable String value);

  /**
   * Set the given, single header value under the given name.
   *
   * @param name the header name
   * @param value the header value
   * @throws UnsupportedOperationException if adding headers is not supported
   * @see ReadOnlyHttpHeaders
   */
  protected abstract @Nullable List<String> setHeader(String name, String value);

  /**
   * Set the header values for the given header name, replacing any existing values.
   *
   * @param name the header name
   * @param values the list of header values
   * @return the previous value associated with the specified header name,
   * or {@code null} if there was no mapping for the name
   * @throws UnsupportedOperationException if setting headers is not supported
   * @see ReadOnlyHttpHeaders
   */
  protected abstract @Nullable List<String> setHeader(String name, Collection<String> values);

  /**
   * Remove all headers from this HttpHeaders instance.
   */
  public abstract void clear();

  /**
   * Return the number of headers in the collection.
   * <p>This can be inflated: see the {@link HttpHeaders class level javadoc}
   * for details.
   */
  public abstract int size();

  /**
   * Returns {@code true} if this HttpHeaders contains no header entries.
   *
   * @return {@code true} if this map contains no mappings
   */
  public abstract boolean isEmpty();

  /**
   * Get the list of values associated with the given header name, or null.
   * <p>To ensure support for double-quoted values, see also
   * {@link #getValuesAsList(String)}.
   *
   * @param name the header name
   * @see #getValuesAsList(String)
   */
  public abstract @Nullable List<String> get(String name);

  /**
   * Removes the header with the given name.
   *
   * @param name the header name
   * @return the previous value associated with the specified header name,
   * or {@code null} if there was no mapping for the name
   */
  public abstract @Nullable List<String> remove(String name);

  /**
   * Returns a {@link Set} view of the header names contained in this header.
   * <p>
   * This method is generally used for traversing headers rather than modifying them.
   * To modify headers, use the corresponding method within this class.
   *
   * @return a set of the header names
   */
  public abstract Set<String> names();

  /**
   * Returns a {@link Set} view of the mappings contained in this header.
   * <p>
   * This method is generally used for traversing headers rather than modifying them.
   * To modify headers, use the corresponding method within this class.
   *
   * @return a set view of the mappings contained in this header
   */
  public abstract Set<Map.Entry<String, List<String>>> entries();

  @Override
  public boolean equals(Object obj) {
    if (obj == this) {
      return true;
    }
    return obj instanceof HttpHeaders other &&
            Objects.equals(entries(), other.entries());
  }

  @Override
  public int hashCode() {
    return entries().hashCode();
  }

  @Override
  public String toString() {
    return formatHeaders(this);
  }

  // ---------------------------------------------------------------------
  // Static Methods
  // ---------------------------------------------------------------------

  /**
   * Helps to format HTTP header values, as HTTP header values themselves can
   * contain comma-separated values, can become confusing with regular
   * {@link Map} formatting that also uses commas between entries.
   *
   * @param headers the headers to format
   * @return the headers to a String
   */
  public static String formatHeaders(HttpHeaders headers) {
    return headers.entries().stream()
            .map(entry -> {
              List<String> values = entry.getValue();
              return "%s:%s".formatted(entry.getKey(), values.size() == 1
                      ? "\"%s\"".formatted(values.get(0))
                      : values.stream().map("\"%s\""::formatted).collect(Collectors.joining(", ")));
            })
            .collect(Collectors.joining(", ", "[", "]"));
  }

  /**
   * Encode the given username and password into Basic Authentication credentials.
   * <p>The encoded credentials returned by this method can be supplied to
   * {@link #setBasicAuth(String)} to set the Basic Authentication header.
   *
   * @param username the username
   * @param password the password
   * @param charset the charset to use to convert the credentials into an octet
   * sequence. Defaults to {@linkplain StandardCharsets#ISO_8859_1 ISO-8859-1}.
   * @throws IllegalArgumentException if {@code username} or {@code password}
   * contains characters that cannot be encoded to the given charset
   * @see #setBasicAuth(String)
   * @see #setBasicAuth(String, String)
   * @see #setBasicAuth(String, String, Charset)
   * @see <a href="https://tools.ietf.org/html/rfc7617">RFC 7617</a>
   */
  public static String encodeBasicAuth(String username, String password, @Nullable Charset charset) {
    Assert.notNull(username, "Username is required");
    Assert.doesNotContain(username, ":", "Username must not contain a colon");
    Assert.notNull(password, "Password is required");
    if (charset == null) {
      charset = StandardCharsets.ISO_8859_1;
    }

    CharsetEncoder encoder = charset.newEncoder();
    if (!encoder.canEncode(username) || !encoder.canEncode(password)) {
      throw new IllegalArgumentException(
              "Username or password contains characters that cannot be encoded to " + charset.displayName());
    }

    String credentialsString = username + ":" + password;
    byte[] encodedBytes = Base64.getEncoder().encode(credentialsString.getBytes(charset));
    return new String(encodedBytes, charset);
  }

  /**
   * Checks if the given {@link HttpHeaders} is not null and contains at least one header entry.
   *
   * @param headers the headers to check, may be {@code null}
   * @return {@code true} if the headers are not null and not empty; {@code false} otherwise
   */
  @Contract("null -> false")
  public static boolean isNotEmpty(@Nullable HttpHeaders headers) {
    return headers != null && !headers.isEmpty();
  }

  /**
   * Returns an empty, unmodifiable {@code HttpHeaders} instance.
   *
   * @return an empty read-only HTTP headers object
   */
  @Unmodifiable
  public static HttpHeaders empty() {
    return ReadOnlyHttpHeaders.EMPTY;
  }

  /**
   * Returns a new, modifiable {@link DefaultHttpHeaders} instance.
   *
   * @return a new writable HTTP headers object
   */
  @Modifiable
  public static DefaultHttpHeaders forWritable() {
    return new DefaultHttpHeaders();
  }

  /**
   * Construct a new {@code HttpHeaders} instance backed by an existing map.
   * <p>This constructor is available as an optimization for adapting to existing
   * headers map structures, primarily for internal use within the framework.
   *
   * @param headers the original map
   * @return the adapted multi-value map (wrapping the original map)
   */
  @Modifiable
  public static DefaultHttpHeaders forWritable(MultiValueMap<String, String> headers) {
    return new DefaultHttpHeaders(headers);
  }

  /**
   * Create a new, mutable {@code HttpHeaders} instance and copy the supplied
   * headers to that new instance.
   * <p>Changes to the returned {@code HttpHeaders} will not affect the
   * supplied headers map.
   *
   * @param headers the headers to copy
   */
  @Modifiable
  public static HttpHeaders copyOf(@Nullable Map<String, List<String>> headers) {
    return new DefaultHttpHeaders(headers);
  }

  /**
   * Create a new, mutable {@code HttpHeaders} instance and copy the supplied
   * headers to that new instance.
   * <p>Changes to the returned {@code HttpHeaders} will not affect the
   * supplied {@code HttpHeaders}.
   *
   * @param headers the headers to copy
   */
  @Modifiable
  public static HttpHeaders copyOf(@Nullable HttpHeaders headers) {
    HttpHeaders result = HttpHeaders.forWritable();
    result.addAll(headers);
    return result;
  }

  // Package-private: used in ResponseCookie
  static String formatDate(long date) {
    return DATE_FORMATTER.format(Instant.ofEpochMilli(date).atZone(GMT));
  }

}
