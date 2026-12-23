package com.krikbuzz.match;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** One live match (only "demo" exists). Holds the seq counter and the current cycle. */
@Entity
@Table(name = "matches")
public class Match {

	@Id
	private String id;

	@Column(nullable = false)
	private String title;

	@Column(name = "team_a", nullable = false)
	private String teamA;

	@Column(name = "team_b", nullable = false)
	private String teamB;

	/** Seq of the last ball bowled; the next ball gets lastSeq + 1 (no gaps). */
	@Column(name = "last_seq", nullable = false)
	private long lastSeq;

	@Column(nullable = false)
	private int cycle;

	@Column(name = "cycle_start_seq", nullable = false)
	private long cycleStartSeq;

	@Column(name = "prev_cycle_start_seq")
	private Long prevCycleStartSeq;

	@Column(name = "created_at", nullable = false, insertable = false, updatable = false)
	private Instant createdAt;

	protected Match() {
	}

	public String getId() { return id; }
	public String getTitle() { return title; }
	public String getTeamA() { return teamA; }
	public String getTeamB() { return teamB; }
	public long getLastSeq() { return lastSeq; }
	public int getCycle() { return cycle; }
	public long getCycleStartSeq() { return cycleStartSeq; }
	public Long getPrevCycleStartSeq() { return prevCycleStartSeq; }
	public Instant getCreatedAt() { return createdAt; }

	public void setLastSeq(long lastSeq) { this.lastSeq = lastSeq; }
	public void setCycle(int cycle) { this.cycle = cycle; }
	public void setCycleStartSeq(long cycleStartSeq) { this.cycleStartSeq = cycleStartSeq; }
	public void setPrevCycleStartSeq(Long prevCycleStartSeq) { this.prevCycleStartSeq = prevCycleStartSeq; }

}
