package giis.socialnetwork.e2e.functional.dto;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

/** Gson that also reads an empty object as an empty list, since the gateway's Lua encoder serialises empty arrays as {@code {}}. */
public final class ApiJson {

    private static final Gson GSON = new GsonBuilder()
            .registerTypeHierarchyAdapter(List.class, new LenientListDeserializer())
            .create();

    private ApiJson() {}

    public static <T> List<T> parseList(String json, Class<T> type) {
        List<T> items = GSON.fromJson(json, TypeToken.getParameterized(List.class, type).getType());
        if (items == null) {
            throw new JsonParseException("Expected a JSON array but the body was: '" + json + "'");
        }
        return items;
    }

    private static final class LenientListDeserializer implements JsonDeserializer<List<?>> {
        @Override
        public List<?> deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context) {
            List<Object> list = new ArrayList<Object>();
            if (json.isJsonObject() && json.getAsJsonObject().entrySet().isEmpty()) {
                return list;
            }
            if (!json.isJsonArray()) {
                throw new JsonParseException("Expected a JSON array or {} but got: " + json);
            }
            Type elementType = ((ParameterizedType) typeOfT).getActualTypeArguments()[0];
            for (JsonElement element : json.getAsJsonArray()) {
                list.add(context.deserialize(element, elementType));
            }
            return list;
        }
    }
}
