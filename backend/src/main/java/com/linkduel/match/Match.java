package com.linkduel.match;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "matches")
public class Match {
    @Id
    @Column(columnDefinition = "char(36)")
    private String id;

    @Column(name = "room_id", nullable = false, columnDefinition = "char(36)")
    private String roomId;

    @Column(name = "player_a_id", nullable = false)
    private Long playerAId;

    @Column(name = "player_b_id", nullable = false)
    private Long playerBId;

    @Column(name = "board_size", nullable = false)
    private int boardSize;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "winner_id")
    private Long winnerId;

    @Column(name = "loser_id")
    private Long loserId;

    @Column(name = "player_a_score", nullable = false)
    private int playerAScore;

    @Column(name = "player_b_score", nullable = false)
    private int playerBScore;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    @Column(name = "settlement_version", nullable = false)
    private int settlementVersion;

    protected Match() {
    }

    public Match(String id, String roomId, Long playerAId, Long playerBId, int boardSize) {
        this.id = id;
        this.roomId = roomId;
        this.playerAId = playerAId;
        this.playerBId = playerBId;
        this.boardSize = boardSize;
        this.status = "RUNNING";
        this.startedAt = Instant.now();
    }

    public String getId() { return id; }
    public String getRoomId() { return roomId; }
    public Long getPlayerAId() { return playerAId; }
    public Long getPlayerBId() { return playerBId; }
    public int getPlayerAScore() { return playerAScore; }
    public int getPlayerBScore() { return playerBScore; }
    public String getStatus() { return status; }
    public Long getWinnerId() { return winnerId; }
    public Long getLoserId() { return loserId; }
    public int getSettlementVersion() { return settlementVersion; }

    public void setScores(int playerAScore, int playerBScore) {
        this.playerAScore = playerAScore;
        this.playerBScore = playerBScore;
    }

    public void finish(Long winnerId, Long loserId, int playerAScore, int playerBScore) {
        this.status = "FINISHED";
        this.winnerId = winnerId;
        this.loserId = loserId;
        this.playerAScore = playerAScore;
        this.playerBScore = playerBScore;
        this.finishedAt = Instant.now();
        this.settlementVersion = 1;
    }
}
