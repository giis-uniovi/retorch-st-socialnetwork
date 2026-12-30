package giis.socialnetwork.e2e.functional.common;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static giis.socialnetwork.e2e.functional.utils.ApiAssert.assertStatus;
import static java.net.HttpURLConnection.HTTP_OK;

/** Base class for API tests: tracks sessions, closes them after the class, and provides fixtures. */
@Tag("api")
public class BaseApiClass {

    private static final Logger log = LoggerFactory.getLogger(BaseApiClass.class);
    private static final List<SocialNetworkApi> SESSIONS = new ArrayList<SocialNetworkApi>();

    private static String sutUrl;
    /** Cookie-less session for unauthenticated calls. */
    protected static SocialNetworkApi anonymous;

    @BeforeAll
    static void setupAll() throws IOException {
        sutUrl = SutConfig.resolveSutUrl();
        log.info("API base URL: {}", sutUrl);
        anonymous = newSession();
    }

    @AfterAll
    static void tearDownAll() {
        for (SocialNetworkApi session : SESSIONS) {
            session.close();
        }
        SESSIONS.clear();
    }

    protected static SocialNetworkApi newSession() {
        SocialNetworkApi session = new SocialNetworkApi(sutUrl);
        SESSIONS.add(session);
        return session;
    }

    /** Registers a unique user and logs in with a dedicated session. */
    protected ApiUser createUser(String label) {
        TestUser user = TestUser.generate(label);
        SocialNetworkApi session = newSession();
        long userId = session.registerAndLogin(user);
        return new ApiUser(user.username, userId, session);
    }

    /** Registers {@code user} (anonymous session) and fails the arrangement unless HTTP 200. */
    protected void registerOrFail(TestUser user) {
        assertStatus(HTTP_OK, anonymous.register(user.username, user.password),
                "Arrange: registering user '" + user.username + "'");
    }

    protected ApiUser addFollower(ApiUser author) {
        ApiUser follower = createUser("follower");
        followOrFail(follower, author);
        return follower;
    }

    /** Author with one follower, so that composing also reaches a home timeline. */
    protected ApiUser createAuthorWithFollower(String label) {
        ApiUser author = createUser(label);
        addFollower(author);
        return author;
    }

    protected void followOrFail(ApiUser follower, ApiUser followee) {
        assertStatus(HTTP_OK, anonymous.follow(follower.username, followee.username),
                "Arrange: '" + follower.username + "' following '" + followee.username + "'");
    }

    protected void composePostOrFail(ApiUser author, String text) {
        assertStatus(HTTP_OK, author.compose(text),
                "Arrange: composing a post as '" + author.username + "'");
    }
}
