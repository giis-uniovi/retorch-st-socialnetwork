package giis.socialnetwork.e2e.functional.common;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import giis.socialnetwork.e2e.functional.dto.ApiJson;
import giis.socialnetwork.e2e.functional.dto.Post;

import java.io.Closeable;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.OptionalLong;
import java.util.stream.Collectors;

import static java.net.HttpURLConnection.HTTP_OK;

/** Typed facade over the Social Network HTTP API; one instance is one session (the login cookie is per instance). */
public class SocialNetworkApi implements Closeable {

    private static final String REGISTER = "/api/user/register";
    private static final String LOGIN = "/api/user/login";
    private static final String FOLLOW = "/api/user/follow";
    private static final String UNFOLLOW = "/api/user/unfollow";
    private static final String GET_FOLLOWER = "/api/user/get_follower";
    private static final String GET_FOLLOWEE = "/api/user/get_followee";
    private static final String COMPOSE = "/wrk2-api/post/compose";
    private static final String USER_TIMELINE_READ = "/wrk2-api/user-timeline/read";
    private static final String HOME_TIMELINE_READ = "/wrk2-api/home-timeline/read";
    private static final String LOGIN_COOKIE = "login_token";
    private static final int DEFAULT_PAGE_STOP = 10;

    private final ApiClient client;

    public SocialNetworkApi(String sutUrl) {
        this.client = new ApiClient(sutUrl);
    }

    /** {@code POST /api/user/register}: 200 on success. */
    public int register(String username, String password) {
        return client.postForm(REGISTER, "first_name", "E2E", "last_name", "User",
                "username", username, "password", password);
    }

    /** Register request with {@code first_name} omitted (HTTP 400). */
    public int registerWithoutFirstName(String username, String password) {
        return client.postForm(REGISTER, "last_name", "User", "username", username, "password", password);
    }

    /** Registers {@code user} and logs in with this session; throws {@link IllegalStateException} unless registration returns 200. */
    public long registerAndLogin(TestUser user) {
        int status = register(user.username, user.password);
        if (status != HTTP_OK) {
            throw new IllegalStateException("Registering user '" + user.username + "' returned HTTP " + status);
        }
        return login(user.username, user.password);
    }

    /** Logs in and returns the {@code user_id} from the JWT; throws {@link IllegalStateException} if no token is issued. */
    public long login(String username, String password) {
        OptionalLong userId = tryLogin(username, password);
        if (!userId.isPresent()) {
            throw new IllegalStateException("No login_token cookie after login for user: " + username);
        }
        return userId.getAsLong();
    }

    /** Login attempt (clears cookies first); empty when no {@code login_token} cookie is set. */
    public OptionalLong tryLogin(String username, String password) {
        client.clearCookies();
        loginStatus(username, password);
        String token = client.cookieValue(LOGIN_COOKIE);
        return token == null ? OptionalLong.empty() : OptionalLong.of(parseUserIdFromJwt(token));
    }

    /** Login status only; login.lua reports an authentication failure as HTTP 500. */
    public int loginStatus(String username, String password) {return client.postForm(LOGIN, "username", username, "password", password);}

    /** {@code POST /api/user/follow} (no auth required): 200 on success. */
    public int follow(String userName, String followeeName) {
        return client.postForm(FOLLOW, "user_name", userName, "followee_name", followeeName);
    }

    /** {@code POST /api/user/unfollow} (no auth required): 200, also when the user was not followed. */
    public int unfollow(String userName, String followeeName) {
        return client.postForm(UNFOLLOW, "user_name", userName, "followee_name", followeeName);
    }

    /** {@code GET /api/user/get_follower} for the logged-in user (needs the login cookie). */
    public List<Long> followerIds() {return ids(GET_FOLLOWER, "follower_id");}

    /** {@code GET /api/user/get_followee} for the logged-in user (needs the login cookie). */
    public List<Long> followeeIds() {return ids(GET_FOLLOWEE, "followee_id");}

    /** Status of get_followee for the logged-in user; 500 when the user has no followee (known quirk). */
    public int followeesStatus() {return client.getStatus(GET_FOLLOWEE);}

    /** Status of get_follower; 401 without a login cookie. */
    public int followersStatus() {return client.getStatus(GET_FOLLOWER);}

    /** {@code POST /wrk2-api/post/compose}: 200 on success (HTTP 500 if the author has no follower). */
    public int compose(String username, long userId, String text) {return compose(username, userId, text, "[]", "[]");}

    /** Compose with media; {@code mediaIds}/{@code mediaTypes} are JSON array strings, e.g. {@code ["png"]}. */
    public int compose(String username, long userId, String text, String mediaIds, String mediaTypes) {
        return client.postForm(COMPOSE, "username", username, "user_id", String.valueOf(userId), "text", text,
                "media_ids", mediaIds, "media_types", mediaTypes, "post_type", "0");
    }

    /** First page ({@code 0..10}) of the user timeline. */
    public List<Post> userTimeline(long userId) {return userTimeline(userId, 0, DEFAULT_PAGE_STOP);}

    /** User timeline, newest first, {@code stop} exclusive. */
    public List<Post> userTimeline(long userId, int start, int stop) {
        return ApiJson.parseList(client.getBody(timelinePath(USER_TIMELINE_READ, userId, start, stop)), Post.class);
    }

    /** First page ({@code 0..10}) of the home timeline. */
    public List<Post> homeTimeline(long userId) {return homeTimeline(userId, 0, DEFAULT_PAGE_STOP);}

    /** Home timeline (followed users' posts), newest first; an empty-object body yields an empty list. */
    public List<Post> homeTimeline(long userId, int start, int stop) {
        return ApiJson.parseList(client.getBody(timelinePath(HOME_TIMELINE_READ, userId, start, stop)), Post.class);
    }

    /** Status without params (HTTP 400). */
    public int userTimelineStatusWithoutParams() {return client.getStatus(USER_TIMELINE_READ);}

    /** Status without params (HTTP 400). */
    public int homeTimelineStatusWithoutParams() {return client.getStatus(HOME_TIMELINE_READ);}

    @Override
    public void close() {
        client.close();
    }

    private List<Long> ids(String path, String field) {
        return ApiJson.parseList(client.getBody(path), JsonObject.class).stream()
                .map(entry -> entry.get(field).getAsLong())
                .collect(Collectors.toList());
    }

    private static String timelinePath(String base, long userId, int start, int stop) {
        return base + "?user_id=" + userId + "&start=" + start + "&stop=" + stop;
    }

    /** Reads {@code user_id} from the JWT payload (signature not verified). */
    private static long parseUserIdFromJwt(String jwt) {
        String payload = jwt.split("\\.")[1];
        String json = new String(Base64.getUrlDecoder().decode(payload), StandardCharsets.UTF_8);
        return JsonParser.parseString(json).getAsJsonObject().get("user_id").getAsLong();
    }
}
