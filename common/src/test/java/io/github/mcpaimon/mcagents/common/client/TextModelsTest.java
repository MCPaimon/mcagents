package io.github.mcpaimon.mcagents.common.client;

import io.github.mcengine.mclibs.common.http.HttpResult;
import io.github.mcengine.mclibs.common.text.ErrorText;
import io.github.mcpaimon.mcagents.api.database.AiPlatform;
import io.github.mcpaimon.mcagents.common.AiPlatforms.Target;
import io.github.mcpaimon.mcagents.common.ProviderSettings;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Only a model that writes text can be chosen. */
class TextModelsTest {

    private static final AiPlatform OPENROUTER = new AiPlatform(1, AiPlatform.OPENROUTER, ProviderSettings.DEFAULT_URL);
    private static final AiPlatform OPENAI = new AiPlatform(2, "openai", "https://api.openai.com/v1");
    private static final Map<String, String> MAKES = Map.of("a/text", "\"text\"", "a/text:free", "\"text\"", "a/picture", "\"image\"",
            "a/both", "\"image\",\"text\"", "openrouter/auto", "\"text\",\"image\"", "a/video", "\"video\"", "a/speech", "\"speech\"");

    private String answer = "OK";

    private final TextModels models = new TextModels((ModelClient) Proxy.newProxyInstance(ModelClient.class.getClassLoader(),
            new Class<?>[] {ModelClient.class}, (self, method, arguments) -> this.answer == null
                    ? CompletableFuture.failedFuture(new IllegalStateException("This is not a chat model."))
                    : CompletableFuture.completedFuture(new ModelReply<>(this.answer, null))), call -> {
        String model = call.uri().getPath().substring("/api/v1/model/".length());
        String made = MAKES.get(model);
        return CompletableFuture.completedFuture(model.equals("a/down") ? result(503, "") : made == null ? result(404, "{}")
                : result(200, "{\"data\":{\"architecture\":{\"output_modalities\":[" + made + "]}}}"));
    });

    private static HttpResult result(int status, String body) {
        return new HttpResult(status, Map.of(), body.getBytes(StandardCharsets.UTF_8), null);
    }

    private String refusal(AiPlatform platform, String model, String key) {
        return ErrorText.of(assertThrows(CompletionException.class,
                () -> this.models.check(new Target(platform, model), key).join()));
    }

    @Test
    void aTextModelOfOpenRouterNeedsNoKey() {
        assertEquals("a/text", this.models.check(new Target(OPENROUTER, " A/Text "), "").join());
        assertEquals("a/text:free", this.models.check(new Target(OPENROUTER, "a/text:free"), "").join());
        assertEquals("openrouter/auto", this.models.check(new Target(OPENROUTER, "openrouter/auto"), "").join());
    }

    @Test
    void picturesVideosAndSoundAreRefused() {
        for (String model : new String[] {"a/picture", "a/both", "a/video", "a/speech"}) {
            assertTrue(refusal(OPENROUTER, model, "").contains("not a text model"), model);
        }
    }

    @Test
    void anUnknownNameAndAServiceThatIsDownAreToldApart() {
        assertTrue(refusal(OPENROUTER, "a/typo", "").contains("has no model named a/typo"));
        assertTrue(refusal(OPENROUTER, "a/down", "").contains("Try again later"));
        for (String model : new String[] {"", "text", "a/../keys", "a/b c", "a/b?x=1", "a/b/c"}) {
            refusal(OPENROUTER, model, "");
        }
    }

    @Test
    void aModelOfAnotherProviderHasToAnswerOnTheKeyOfThePerson() {
        assertTrue(refusal(OPENAI, "Gpt-5", "").contains("/agents token set openai"));
        assertEquals("Gpt-5", this.models.check(new Target(OPENAI, "Gpt-5"), "sk-1").join());
        this.answer = null;
        assertTrue(refusal(OPENAI, "dall-e-3", "sk-1").contains("not a chat model"));
        this.answer = " ";
        assertTrue(refusal(OPENAI, "dall-e-3", "sk-1").contains("did not write anything"));
    }
}
