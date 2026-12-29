package giis.socialnetwork.e2e.functional.tests.api;

import giis.retorch.annotations.AccessMode;
import giis.socialnetwork.e2e.functional.common.BaseApiClass;
import giis.socialnetwork.e2e.functional.common.SocialNetworkApi;
import giis.socialnetwork.e2e.functional.common.TestUser;
import giis.socialnetwork.e2e.functional.common.Unique;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static giis.socialnetwork.e2e.functional.utils.ApiAssert.assertStatus;
import static java.net.HttpURLConnection.HTTP_OK;
import static java.net.HttpURLConnection.HTTP_BAD_REQUEST;
import static java.net.HttpURLConnection.HTTP_INTERNAL_ERROR;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** API tests for {@code POST /api/user/register} and {@code /api/user/login}. */
class TestApiUsers extends BaseApiClass {

    @AccessMode(resID = "user", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @Test
    @DisplayName("TestAPIRegisterUser")
    void testAPIRegisterUser() {
        TestUser user = TestUser.generate("reg");

        int status = anonymous.register(user.username, user.password);
        assertStatus(HTTP_OK, status, "Registration (redirect followed)");
    }

    @AccessMode(resID = "user", concurrency = 1, sharing = false, accessMode = "READONLY")
    @Test
    @DisplayName("TestAPIRegisterMissingField")
    void testAPIRegisterMissingField() {
        // first_name omitted: register.lua rejects incomplete arguments.
        int status = anonymous.registerWithoutFirstName("missing" + Unique.next(), "pwd");
        assertStatus(HTTP_BAD_REQUEST, status, "Registration with a missing field");
    }

    @AccessMode(resID = "user", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @Test
    @DisplayName("TestAPILoginUser")
    void testAPILoginUser() {
        TestUser user = TestUser.generate("log");

        registerOrFail(user);

        long userId = newSession().login(user.username, user.password);
        assertTrue(userId > 0, "Parsed user_id from JWT must be a positive integer");
    }

    @Tag("known-quirk")
    @AccessMode(resID = "user", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @Test
    @DisplayName("TestAPIRegisterDuplicateUsername")
    void testAPIRegisterDuplicateUsername() {
        // Known quirk: a duplicate register is a 200.
        TestUser user = TestUser.generate("dup");
        String otherPassword = "other" + Unique.next();

        int first = anonymous.register(user.username, user.password);
        // The Lua gateway swallows the user-service rejection of void Thrift methods, hence the 200.
        int second = anonymous.register(user.username, otherPassword);
        assertAll(
                () -> assertStatus(HTTP_OK, first, "First registration"),
                () -> assertStatus(HTTP_OK, second,
                        "Duplicate registration (redirects like a success, gateway swallows the rejection)"),
                () -> assertTrue(newSession().tryLogin(user.username, user.password).isPresent(),
                        "The original password must still authenticate after a duplicate attempt"),
                () -> assertFalse(newSession().tryLogin(user.username, otherPassword).isPresent(),
                        "The duplicate attempt must not overwrite the account password")
        );
    }

    @Tag("known-quirk")
    @AccessMode(resID = "user", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @Test
    @DisplayName("TestAPILoginWrongPasswordStatus")
    void testAPILoginWrongPasswordStatus() {
        // Known quirk: login.lua surfaces an authentication failure as HTTP 500.
        TestUser user = TestUser.generate("wrongst");
        registerOrFail(user);

        int status = newSession().loginStatus(user.username, "definitely-wrong");
        assertStatus(HTTP_INTERNAL_ERROR, status, "Login with a wrong password");
    }

    @AccessMode(resID = "user", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @Test
    @DisplayName("TestLoginWrongPassword")
    void testLoginWrongPassword() {
        TestUser user = TestUser.generate("wrongpw");
        registerOrFail(user);

        assertAll(
                () -> assertTrue(newSession().tryLogin(user.username, user.password).isPresent(),
                        "Login with the correct password must issue a login_token cookie"),
                () -> assertFalse(newSession().tryLogin(user.username, "definitely-wrong").isPresent(),
                        "Login with a wrong password must not issue a login_token cookie")
        );
    }

    @AccessMode(resID = "user", concurrency = 1, sharing = false, accessMode = "READONLY")
    @Test
    @DisplayName("TestAPILoginUnknownUserIssuesNoToken")
    void testAPILoginUnknownUserIssuesNoToken() {
        SocialNetworkApi session = newSession();
        assertFalse(session.tryLogin("neverregistered" + Unique.next(), "pwd").isPresent(),
                "Login for a never-registered user must not issue a login_token cookie");
    }
}
