CREATE TABLE IF NOT EXISTS ai_platforms (
    id SERIAL PRIMARY KEY,
    display_name TEXT NOT NULL UNIQUE,
    url TEXT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS ai_models (
    platform_id INT NOT NULL,
    model_id TEXT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (platform_id, model_id),
    FOREIGN KEY (platform_id) REFERENCES ai_platforms(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS ai_accounts (
    account_type VARCHAR(50) NOT NULL,
    account_uuid UUID NOT NULL,
    platform_id INT NOT NULL,
    token TEXT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (account_type, account_uuid, platform_id),
    FOREIGN KEY (account_type, account_uuid) REFERENCES accounts (account_type, account_uuid) ON DELETE CASCADE,
    FOREIGN KEY (platform_id) REFERENCES ai_platforms(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS ai_log (
    id BIGSERIAL PRIMARY KEY,
    account_type VARCHAR(50) NOT NULL,
    account_uuid UUID NOT NULL,
    platform_id INT NOT NULL,
    model_id TEXT NOT NULL,
    chat_history TEXT NOT NULL,
    token_total_usage INT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (account_type, account_uuid) REFERENCES accounts (account_type, account_uuid) ON DELETE RESTRICT,
    FOREIGN KEY (account_type, account_uuid, platform_id) REFERENCES ai_accounts(account_type, account_uuid, platform_id) ON DELETE RESTRICT,
    FOREIGN KEY (platform_id, model_id) REFERENCES ai_models(platform_id, model_id) ON DELETE RESTRICT
);

CREATE TABLE IF NOT EXISTS ai_account_active_session (
    account_type VARCHAR(50) NOT NULL,
    account_uuid UUID NOT NULL,
    platform_id INT NOT NULL,
    model_id TEXT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (account_type, account_uuid),
    FOREIGN KEY (account_type, account_uuid) REFERENCES accounts (account_type, account_uuid) ON DELETE CASCADE,
    FOREIGN KEY (platform_id, model_id) REFERENCES ai_models(platform_id, model_id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS ai_account_mode (
    account_type VARCHAR(50) NOT NULL,
    account_uuid UUID NOT NULL,
    agent_mode VARCHAR(16) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (account_type, account_uuid),
    FOREIGN KEY (account_type, account_uuid) REFERENCES accounts (account_type, account_uuid) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS ai_account_limits (
    account_type VARCHAR(50) NOT NULL,
    account_uuid UUID NOT NULL,
    limit_name VARCHAR(16) NOT NULL,
    amount INTEGER NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (account_type, account_uuid, limit_name),
    FOREIGN KEY (account_type, account_uuid) REFERENCES accounts (account_type, account_uuid) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS ai_prompts (
    account_type VARCHAR(50) NOT NULL,
    account_uuid UUID NOT NULL,
    prompt_id TEXT NOT NULL,
    prompt TEXT NOT NULL,
    tools TEXT NOT NULL DEFAULT '',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (account_type, account_uuid, prompt_id),
    FOREIGN KEY (account_type, account_uuid) REFERENCES accounts (account_type, account_uuid) ON DELETE CASCADE
);
