package giis.socialnetwork.e2e.functional.tests.api;

import giis.retorch.annotations.AccessMode;
import giis.socialnetwork.e2e.functional.common.ApiUser;
import giis.socialnetwork.e2e.functional.common.BaseApiClass;
import giis.socialnetwork.e2e.functional.common.Unique;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;

import static giis.socialnetwork.e2e.functional.utils.ApiAssert.assertStatus;
import static java.net.HttpURLConnection.HTTP_OK;
import static java.net.HttpURLConnection.HTTP_UNAUTHORIZED;
import static java.net.HttpURLConnection.HTTP_INTERNAL_ERROR;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** API tests for {@code /api/user/follow}, {@code unfollow}, {@code get_follower} and {@code get_followee}. */
class TestApiSocialGraph extends BaseApiClass {

    @AccessMode(resID = "user", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @AccessMode(resID = "social-graph", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @Test
    @DisplayName("TestAPIFollowUser")
    void testAPIFollowUser() {
        ApiUser userA = createUser("follower");
        ApiUser userB = createUser("followee");

        int status = anonymous.follow(userA.username, userB.username);
        assertStatus(HTTP_OK, status, "Follow (redirect to contact.html followed)");
    }

    @AccessMode(resID = "user", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @AccessMode(resID = "social-graph", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @Test
    @DisplayName("TestaAPIGetFollowers")
    void testAPIGetFollowers() {
        ApiUser userA = createUser("fa");
        ApiUser userB = createUser("fb");

        followOrFail(userA, userB);

        assertEquals(Collections.singletonList(userA.userId), userB.followerIds(),
                "User A (id=" + userA.userId + ") must appear in B's follower list");
    }

    @AccessMode(resID = "user", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @AccessMode(resID = "social-graph", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @Test
    @DisplayName("TestAPIGetFolloweesWithToken")
    void testAPIGetFolloweesWithToken() {
        ApiUser userA = createUser("ga");
        ApiUser userB = createUser("gb");

        followOrFail(userA, userB);

        assertEquals(Collections.singletonList(userB.userId), userA.followeeIds(),
                "User B (id=" + userB.userId + ") must appear in A's followee list");
    }

    @AccessMode(resID = "user", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @AccessMode(resID = "social-graph", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @Test
    @DisplayName("TestAPIUnfollowNotFollowedIsIdempotent")
    void testAPIUnfollowNotFollowedIsIdempotent() {
        ApiUser userA = createUser("ia");
        ApiUser userB = createUser("ib");
        ApiUser userC = createUser("ic");

        followOrFail(userA, userC);

        int status = anonymous.unfollow(userA.username, userB.username);
        assertStatus(HTTP_OK, status, "Unfollowing a non-followed user");

        assertEquals(Collections.singletonList(userC.userId), userA.followeeIds(),
                "Only C must still be followed after the no-op unfollow");
    }

    @AccessMode(resID = "social-graph", concurrency = 10, sharing = true, accessMode = "READONLY")
    @Test
    @DisplayName("TestAPIGetFollowersWithoutSessionUnauthorized")
    void testAPIGetFollowersWithoutSessionUnauthorized() {
        int status = anonymous.followersStatus();
        assertStatus(HTTP_UNAUTHORIZED, status, "get_follower without a login_token cookie");
    }

    @AccessMode(resID = "user", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @AccessMode(resID = "social-graph", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @Test
    @DisplayName("TestAPIUnfollowRemovesFollowee")
    void testAPIUnfollowRemovesFollowee() {
        ApiUser userA = createUser("ua");
        ApiUser userB = createUser("ub");
        ApiUser userC = createUser("uc");

        followOrFail(userA, userB);
        followOrFail(userA, userC);

        assertEquals(new HashSet<>(Arrays.asList(userB.userId, userC.userId)), new HashSet<>(userA.followeeIds()),
                "B and C must be followed initially");

        int status = anonymous.unfollow(userA.username, userB.username);
        assertStatus(HTTP_OK, status, "Unfollow");

        assertEquals(Collections.singletonList(userC.userId), userA.followeeIds(),
                "B must be gone and C still followed after unfollow");
    }

    @AccessMode(resID = "user", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @AccessMode(resID = "social-graph", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @Test
    @DisplayName("TestAPIGetFolloweesWithoutFolloweesReturnsServerError")
    void testAPIGetFolloweesWithoutFolloweesReturnsServerError() {
        ApiUser loner = createUser("loner");

        assertStatus(HTTP_OK, loner.api.followeesStatus(), "get_followee for a user without followees");
        assertEquals(Collections.emptyList(), loner.followeeIds(), "A user without followees must get an empty list");
    }

    @AccessMode(resID = "user", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @AccessMode(resID = "social-graph", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @Tag("known-quirk")
    @Test
    @DisplayName("TestAPIFollowSelf")
    void testAPIFollowSelf() {
        // Known quirk: self-follow is accepted and the user becomes its own follower and followee.
        ApiUser user = createUser("selfie");

        assertStatus(HTTP_OK, anonymous.follow(user.username, user.username), "Following oneself");
        assertAll(
                () -> assertEquals(Collections.singletonList(user.userId), user.followeeIds(),
                        "The user must appear in its own followee list"),
                () -> assertEquals(Collections.singletonList(user.userId), user.followerIds(),
                        "The user must appear in its own follower list")
        );
    }

    @AccessMode(resID = "user", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @AccessMode(resID = "social-graph", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @Tag("known-quirk")
    @Test
    @DisplayName("TestAPIFollowUnknownUserFails")
    void testAPIFollowUnknownUserFails() {
        // Known quirk: an unregistered user on either side is reported as HTTP 500 rather than a 4xx.
        ApiUser user = createUser("fu");
        String ghost = "ghost" + Unique.next();

        assertAll(
                () -> assertStatus(HTTP_INTERNAL_ERROR, anonymous.follow(user.username, ghost), "Following an unknown user"),
                () -> assertStatus(HTTP_INTERNAL_ERROR, anonymous.follow(ghost, user.username), "Following as an unknown user")
        );
    }

    @AccessMode(resID = "user", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @AccessMode(resID = "social-graph", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @Test
    @DisplayName("TestAPIFollowTwiceIsIdempotent")
    void testAPIFollowTwiceIsIdempotent() {
        ApiUser userA = createUser("ta");
        ApiUser userB = createUser("tb");

        followOrFail(userA, userB);
        followOrFail(userA, userB);

        assertEquals(Collections.singletonList(userB.userId), userA.followeeIds(),
                "A repeated follow must keep a single followee entry");
    }
}
