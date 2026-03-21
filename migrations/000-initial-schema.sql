--liquibase formatted sql

--changeset scrapper:1
CREATE TABLE IF NOT EXISTS chats
(
    id         BIGINT PRIMARY KEY, -- Telegram chat_id
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

--changeset scrapper:2
CREATE TABLE IF NOT EXISTS links
(
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    url             TEXT NOT NULL UNIQUE, -- UNIQUE => index
    last_updated_at TIMESTAMPTZ
);

--changeset scrapper:3
CREATE TABLE IF NOT EXISTS subscriptions
(
    id      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    chat_id BIGINT NOT NULL REFERENCES chats (id) ON DELETE CASCADE,
    link_id BIGINT NOT NULL REFERENCES links (id) ON DELETE CASCADE,
    CONSTRAINT uq_chat_link UNIQUE (chat_id, link_id)
);

--changeset scrapper:4
CREATE TABLE IF NOT EXISTS subscription_tags
(
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    subscription_id BIGINT NOT NULL REFERENCES subscriptions (id) ON DELETE CASCADE,
    tag             TEXT   NOT NULL,
    CONSTRAINT uq_subscription_tag UNIQUE (subscription_id, tag)
);

--changeset scrapper:5
CREATE INDEX idx_subscriptions_chat_id ON subscriptions (chat_id);
CREATE INDEX idx_subscriptions_link_id ON subscriptions (link_id);
CREATE INDEX idx_subscription_tags_sub_id ON subscription_tags (subscription_id);
