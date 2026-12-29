package giis.socialnetwork.e2e.functional.dto;

import com.google.gson.Gson;

/** Base of the API response DTOs; prints as JSON so assertion failures show the server's data. */
public abstract class ApiDto {

    private static final Gson GSON = new Gson();

    @Override
    public String toString() {
        return GSON.toJson(this);
    }
}