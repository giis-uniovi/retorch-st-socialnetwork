package giis.socialnetwork.e2e.functional.common;

import java.util.List;

/** A registered and logged-in test user together with its own API session. */
public final class ApiUser {

    public final String username;
    public final long userId;
    public final SocialNetworkApi api;

    public ApiUser(String username, long userId, SocialNetworkApi api) {
        this.username = username;
        this.userId = userId;
        this.api = api;
    }

    /** Composes a post as this user (HTTP 500 if the user has no follower). */
    public int compose(String text) {return api.compose(username, userId, text);}

    /** Composes a post with media; {@code mediaIds}/{@code mediaTypes} are JSON array strings. */
    public int compose(String text, String mediaIds, String mediaTypes) {
        return api.compose(username, userId, text, mediaIds, mediaTypes);
    }

    public List<Long> followerIds() {return api.followerIds();}

    public List<Long> followeeIds() {return api.followeeIds();}
}
