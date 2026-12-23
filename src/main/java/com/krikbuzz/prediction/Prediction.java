package com.krikbuzz.prediction;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** One fan's bucket for one over. points stays null until that over has been bowled and scored. */
@Entity
@Table(name = "predictions")
public class Prediction {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "user_id", nullable = false)
	private long userId;

	@Column(name = "match_id", nullable = false)
	private String matchId;

	@Column(nullable = false)
	private int cycle;

	@Column(nullable = false)
	private short innings;

	@Column(name = "over_no", nullable = false)
	private short overNo;

	@Column(nullable = false)
	private String bucket;

	@Column
	private Short points;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	protected Prediction() {
	}

	public Prediction(long userId, String matchId, int cycle, short innings, short overNo, String bucket, Instant createdAt) {
		this.userId = userId;
		this.matchId = matchId;
		this.cycle = cycle;
		this.innings = innings;
		this.overNo = overNo;
		this.bucket = bucket;
		this.createdAt = createdAt;
	}

	public Long getId() { return id; }
	public long getUserId() { return userId; }
	public String getMatchId() { return matchId; }
	public int getCycle() { return cycle; }
	public short getInnings() { return innings; }
	public short getOverNo() { return overNo; }
	public String getBucket() { return bucket; }
	public Short getPoints() { return points; }

	public void setPoints(Short points) { this.points = points; }

}
