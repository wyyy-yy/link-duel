CREATE TABLE users (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    email VARCHAR(190) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    display_name VARCHAR(80) NOT NULL,
    rating INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL
);

CREATE TABLE matches (
    id CHAR(36) PRIMARY KEY,
    room_id CHAR(36) NOT NULL,
    player_a_id BIGINT NOT NULL,
    player_b_id BIGINT NOT NULL,
    board_size INT NOT NULL,
    status VARCHAR(20) NOT NULL,
    winner_id BIGINT NULL,
    loser_id BIGINT NULL,
    player_a_score INT NOT NULL DEFAULT 0,
    player_b_score INT NOT NULL DEFAULT 0,
    started_at TIMESTAMP(6) NULL,
    finished_at TIMESTAMP(6) NULL,
    settlement_version INT NOT NULL DEFAULT 0,
    CONSTRAINT fk_matches_player_a FOREIGN KEY (player_a_id) REFERENCES users(id),
    CONSTRAINT fk_matches_player_b FOREIGN KEY (player_b_id) REFERENCES users(id),
    CONSTRAINT fk_matches_winner FOREIGN KEY (winner_id) REFERENCES users(id),
    CONSTRAINT fk_matches_loser FOREIGN KEY (loser_id) REFERENCES users(id),
    CONSTRAINT uq_matches_room UNIQUE (room_id)
);

