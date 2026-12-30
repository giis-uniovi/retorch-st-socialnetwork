package giis.socialnetwork.e2e.functional.tests.api;

import giis.retorch.annotations.AccessMode;
import giis.socialnetwork.e2e.functional.common.ApiUser;
import giis.socialnetwork.e2e.functional.common.BaseApiClass;
import giis.socialnetwork.e2e.functional.common.Unique;
import giis.socialnetwork.e2e.functional.dto.Post;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.function.Predicate;

import static giis.socialnetwork.e2e.functional.utils.ApiAssert.assertNoneMatch;
import static giis.socialnetwork.e2e.functional.utils.ApiAssert.assertStatus;
import static java.net.HttpURLConnection.HTTP_OK;
import static java.net.HttpURLConnection.HTTP_BAD_REQUEST;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** API tests for {@code GET /wrk2-api/home-timeline/read}; the feed is filled asynchronously, so tests poll. */
class TestApiTimeline extends BaseApiClass {

    @AccessMode(resID = "user", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @AccessMode(resID = "home-timeline", concurrency = 10, sharing = true, accessMode = "READONLY")
    @Test
    @DisplayName("TestAPIHomeTimelineReturnsArray")
    void testAPIHomeTimelineReturnsArray() {
        ApiUser reader = createUser("htreader");

        List<Post> timeline = anonymous.homeTimeline(reader.userId);
        assertEquals(0, timeline.size(), "A fresh user's home timeline must be empty");
    }

    @AccessMode(resID = "user", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @AccessMode(resID = "post", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @AccessMode(resID = "social-graph", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @AccessMode(resID = "home-timeline", concurrency = 10, sharing = true, accessMode = "READONLY")
    @Test
    @DisplayName("TestAPIHomeTimelineShowsFollowedUserPost")
    void testAPIHomeTimelineShowsFollowedUserPost() {
        ApiUser author = createUser("htauthor");
        ApiUser follower = createUser("htfollower");

        followOrFail(follower, author);

        String uniqueText = "HTpost" + Unique.next();
        composePostOrFail(author, uniqueText);

        awaitHomeTimelinePost(follower.userId, uniqueText);
    }

    @AccessMode(resID = "user", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @AccessMode(resID = "post", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @AccessMode(resID = "social-graph", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @AccessMode(resID = "home-timeline", concurrency = 10, sharing = true, accessMode = "READONLY")
    @Test
    @DisplayName("TestAPIHomeTimelineExcludesOwnPosts")
    void testAPIHomeTimelineExcludesOwnPosts() {
        ApiUser author = createUser("ownauthor");
        ApiUser follower = addFollower(author);

        String uniqueText = "OwnPost" + Unique.next();
        composePostOrFail(author, uniqueText);

        awaitHomeTimelinePost(follower.userId, uniqueText);

        List<Post> authorTimeline = anonymous.homeTimeline(author.userId);
        assertNoneMatch(authorTimeline, p -> uniqueText.equals(p.getText()),
                "The home timeline must not include the reader's own posts");
    }

    @AccessMode(resID = "user", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @AccessMode(resID = "post", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @AccessMode(resID = "social-graph", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @AccessMode(resID = "home-timeline", concurrency = 10, sharing = true, accessMode = "READONLY")
    @Test
    @DisplayName("TestAPIHomeTimelinePagination")
    void testAPIHomeTimelinePagination() {
        ApiUser author = createUser("pgauthor");
        ApiUser follower = addFollower(author);

        for (int i = 1; i <= 3; i++) {
            composePostOrFail(author, "HomePage post " + i + " " + author.username);
        }

        List<Post> all = awaitHomeTimeline(follower.userId, "all three posts", timeline -> timeline.size() >= 3);
        assertEquals(3, all.size(), "The home timeline must contain exactly the three posts");

        List<Post> firstPage = anonymous.homeTimeline(follower.userId, 0, 2);
        List<Post> secondPage = anonymous.homeTimeline(follower.userId, 2, 10);
        assertAll(
                () -> assertEquals(2, firstPage.size(),
                        "start=0&stop=2 must return exactly two posts (stop is exclusive)"),
                () -> assertEquals(1, secondPage.size(), "start=2&stop=10 must return the remaining post"),
                () -> assertEquals("HomePage post 3 " + author.username,
                        all.get(0).getText(),
                        "The home timeline must be ordered newest first"),
                () -> assertEquals("HomePage post 1 " + author.username, secondPage.get(0).getText(),
                        "The second page must contain the oldest post only")
        );
    }

    @AccessMode(resID = "home-timeline", concurrency = 10, sharing = true, accessMode = "READONLY")
    @Test
    @DisplayName("TestAPIHomeTimelineBadRequest")
    void testAPIHomeTimelineBadRequest() {
        int status = anonymous.homeTimelineStatusWithoutParams();
        assertStatus(HTTP_BAD_REQUEST, status, "Home timeline read without required params");
    }

    @AccessMode(resID = "user", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @AccessMode(resID = "post", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @AccessMode(resID = "social-graph", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @AccessMode(resID = "home-timeline", concurrency = 10, sharing = true, accessMode = "READONLY")
    @Test
    @DisplayName("TestAPIHomeTimelineStopsAfterUnfollow")
    void testAPIHomeTimelineStopsAfterUnfollow() {
        ApiUser author = createUser("unfauthor");
        ApiUser leaver = addFollower(author);
        ApiUser stayer = addFollower(author);

        assertStatus(HTTP_OK, anonymous.unfollow(leaver.username, author.username), "Unfollow");

        String uniqueText = "AfterUnfollow" + Unique.next();
        composePostOrFail(author, uniqueText);

        // Wait for the remaining follower first, so the negative check on the leaver is not a blind wait.
        awaitHomeTimelinePost(stayer.userId, uniqueText);
        assertNoneMatch(anonymous.homeTimeline(leaver.userId), p -> uniqueText.equals(p.getText()),
                "A post composed after the unfollow must not reach the former follower");
    }

    @AccessMode(resID = "user", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @AccessMode(resID = "post", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @AccessMode(resID = "social-graph", concurrency = 1, sharing = false, accessMode = "READWRITE")
    @AccessMode(resID = "home-timeline", concurrency = 10, sharing = true, accessMode = "READONLY")
    @Test
    @DisplayName("TestAPIHomeTimelineMergesTwoAuthorsNewestFirst")
    void testAPIHomeTimelineMergesTwoAuthorsNewestFirst() {
        ApiUser first = createUser("mergea");
        ApiUser second = createUser("mergeb");
        ApiUser reader = createUser("mergereader");
        followOrFail(reader, first);
        followOrFail(reader, second);

        String firstText = "FromFirst" + Unique.next();
        String secondText = "FromSecond" + Unique.next();
        composePostOrFail(first, firstText);
        awaitHomeTimelinePost(reader.userId, firstText);
        composePostOrFail(second, secondText);

        List<Post> timeline = awaitHomeTimeline(reader.userId, "both posts", t -> t.size() >= 2);
        assertAll(
                () -> assertEquals(secondText, timeline.get(0).getText(), "The newest post must come first"),
                () -> assertEquals(firstText, timeline.get(1).getText(), "The older post must come second")
        );
    }

    /** Polls the home timeline until it contains a post with {@code text}. */
    private List<Post> awaitHomeTimelinePost(long userId, String text) {
        return awaitHomeTimeline(userId, "a post with text '" + text + "'",
                timeline -> timeline.stream().anyMatch(p -> text.equals(p.getText())));
    }

    /** Polls the home timeline until {@code done} holds; the timeout failure includes the last read. */
    private List<Post> awaitHomeTimeline(long userId, String expectation, Predicate<List<Post>> done) {
        return await("Home timeline of user " + userId + " must contain " + expectation)
                .atMost(Duration.ofSeconds(15))
                .pollInterval(Duration.ofMillis(500))
                .until(() -> anonymous.homeTimeline(userId), done);
    }
}
