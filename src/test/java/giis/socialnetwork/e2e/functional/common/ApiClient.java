package giis.socialnetwork.e2e.functional.common;

import org.apache.http.HttpEntity;
import org.apache.http.NameValuePair;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.entity.UrlEncodedFormEntity;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.client.methods.HttpUriRequest;
import org.apache.http.cookie.Cookie;
import org.apache.http.impl.client.BasicCookieStore;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.impl.client.LaxRedirectStrategy;
import org.apache.http.message.BasicNameValuePair;
import org.apache.http.util.EntityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Closeable;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static java.net.HttpURLConnection.HTTP_OK;

/** Thin HTTP client with its own cookie store (one instance = one session); paths are relative to the base URL. */
public class ApiClient implements Closeable {

    private static final Logger log = LoggerFactory.getLogger(ApiClient.class);

    private static final int CONNECT_TIMEOUT_MS = 10_000;
    private static final int SOCKET_TIMEOUT_MS = 30_000;
    private static final int CONNECTION_REQUEST_TIMEOUT_MS = 10_000;

    private static final class Response {
        private final int status;
        private final String body;

        private Response(int status, String body) {
            this.status = status;
            this.body = body;
        }
    }

    private final String baseUrl;
    private final BasicCookieStore cookieStore = new BasicCookieStore();
    private final CloseableHttpClient httpClient = HttpClients.custom()
            .setDefaultRequestConfig(RequestConfig.custom()
                    .setConnectTimeout(CONNECT_TIMEOUT_MS)
                    .setSocketTimeout(SOCKET_TIMEOUT_MS)
                    .setConnectionRequestTimeout(CONNECTION_REQUEST_TIMEOUT_MS)
                    .build())
            .setDefaultCookieStore(cookieStore)
            .setRedirectStrategy(new LaxRedirectStrategy())
            .build();

    public ApiClient(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    private Response execute(HttpUriRequest request) {
        try (CloseableHttpResponse response = httpClient.execute(request)) {
            HttpEntity entity = response.getEntity();
            String body = entity != null ? EntityUtils.toString(entity) : "";
            int status = response.getStatusLine().getStatusCode();
            log.debug("{} {} -> {} ({} chars)", request.getMethod(), request.getURI(), status, body.length());
            return new Response(status, body);
        } catch (IOException e) {
            throw new UncheckedIOException(request.getMethod() + " " + request.getURI() + " failed", e);
        }
    }

    public int getStatus(String path) {
        return execute(new HttpGet(baseUrl + path)).status;
    }

    /** Body of a GET; throws {@link IllegalStateException} unless the status is 200. */
    public String getBody(String path) {
        Response response = execute(new HttpGet(baseUrl + path));
        if (response.status != HTTP_OK) {
            throw new IllegalStateException("GET " + path + " returned HTTP " + response.status
                    + ": " + response.body.trim());
        }
        return response.body;
    }

    /** POSTs a url-encoded form given as alternating names and values; returns the status. */
    public int postForm(String path, String... namesAndValues) {
        List<NameValuePair> params = new ArrayList<NameValuePair>();
        for (int i = 0; i < namesAndValues.length; i += 2) {
            params.add(new BasicNameValuePair(namesAndValues[i], namesAndValues[i + 1]));
        }
        HttpPost request = new HttpPost(baseUrl + path);
        request.setEntity(new UrlEncodedFormEntity(params, StandardCharsets.UTF_8));
        return execute(request).status;
    }

    /** Value of the cookie with the given name, or {@code null}. */
    public String cookieValue(String name) {
        for (Cookie cookie : cookieStore.getCookies()) {
            if (name.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    public void clearCookies() {
        cookieStore.clear();
    }

    @Override
    public void close() {
        try {
            httpClient.close();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
