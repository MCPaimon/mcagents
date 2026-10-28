package io.github.mcpaimon.mcagents.common.database.mongodb;

import com.mongodb.client.model.Filters;
import org.bson.conversions.Bson;

/**
 * The filters {@link MCAgentsMongoDB} selects an owner's documents with. Every
 * account, session, log, and prompt is keyed by the owner's type and
 * identifier, so the same filter shapes repeat across the collections.
 */
final class MongoFilters {

    /**
     * Prevents instantiation: this class is a holder of static filters.
     */
    private MongoFilters() {
    }

    /**
     * Selects every document of one owner.
     *
     * @param accountType The owner's type.
     * @param accountUuid The owner's identifier.
     * @return The filter.
     */
    static Bson owner(String accountType, String accountUuid) {
        return Filters.and(
                Filters.eq("account_type", accountType),
                Filters.eq("account_uuid", accountUuid));
    }

    /**
     * Selects one owner's account on one platform.
     *
     * @param accountType The owner's type.
     * @param accountUuid The owner's identifier.
     * @param platformId  The platform id.
     * @return The filter.
     */
    static Bson account(String accountType, String accountUuid, int platformId) {
        return Filters.and(
                Filters.eq("account_type", accountType),
                Filters.eq("account_uuid", accountUuid),
                Filters.eq("platform_id", platformId));
    }

    /**
     * Selects one of an owner's prompts.
     *
     * @param accountType The owner's type.
     * @param accountUuid The owner's identifier.
     * @param promptId    The prompt id.
     * @return The filter.
     */
    static Bson prompt(String accountType, String accountUuid, String promptId) {
        return Filters.and(
                Filters.eq("account_type", accountType),
                Filters.eq("account_uuid", accountUuid),
                Filters.eq("prompt_id", promptId));
    }

    /**
     * Selects one model of one platform.
     *
     * @param platformId The platform id.
     * @param modelId    The model id.
     * @return The filter.
     */
    static Bson model(int platformId, String modelId) {
        return Filters.and(Filters.eq("platform_id", platformId), Filters.eq("model_id", modelId));
    }
}
