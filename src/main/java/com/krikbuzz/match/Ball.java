package com.krikbuzz.match;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * One delivery, stored with its seq and the score right after it (the snapshot), so any ball can be
 * shown or replayed without recomputing the innings. smallint columns map to short fields because
 * ddl-auto=validate checks the column types exactly.
 */
@Entity
@Table(name = "balls")
public class Ball {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "match_id", nullable = false)
	private String matchId;

	@Column(nullable = false)
	private long seq;

	@Column(nullable = false)
	private int cycle;

	@Column(nullable = false)
	private short innings;

	@Column(name = "over_no", nullable = false)
	private short overNo;

	@Column(name = "ball_in_over", nullable = false)
	private short ballInOver;

	@Column(nullable = false)
	private boolean legal;

	@Column(nullable = false)
	private String batter;

	@Column(nullable = false)
	private String bowler;

	@Column(name = "runs_bat", nullable = false)
	private short runsBat;

	@Column(nullable = false)
	private short extras;

	/** WIDE, NO_BALL or null. */
	@Column(name = "extra_type")
	private String extraType;

	@Column(nullable = false)
	private boolean wicket;

	@Column(name = "wicket_kind")
	private String wicketKind;

	@Column(name = "team_runs", nullable = false)
	private int teamRuns;

	@Column(name = "team_wickets", nullable = false)
	private short teamWickets;

	@Column(name = "legal_balls", nullable = false)
	private short legalBalls;

	@Column
	private Integer target;

	@Column
	private String commentary;

	/** AI or TEMPLATE. */
	@Column(name = "commentary_source")
	private String commentarySource;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	public Ball() {
	}

	public Long getId() { return id; }
	public String getMatchId() { return matchId; }
	public long getSeq() { return seq; }
	public int getCycle() { return cycle; }
	public short getInnings() { return innings; }
	public short getOverNo() { return overNo; }
	public short getBallInOver() { return ballInOver; }
	public boolean isLegal() { return legal; }
	public String getBatter() { return batter; }
	public String getBowler() { return bowler; }
	public short getRunsBat() { return runsBat; }
	public short getExtras() { return extras; }
	public String getExtraType() { return extraType; }
	public boolean isWicket() { return wicket; }
	public String getWicketKind() { return wicketKind; }
	public int getTeamRuns() { return teamRuns; }
	public short getTeamWickets() { return teamWickets; }
	public short getLegalBalls() { return legalBalls; }
	public Integer getTarget() { return target; }
	public String getCommentary() { return commentary; }
	public String getCommentarySource() { return commentarySource; }
	public Instant getCreatedAt() { return createdAt; }

	public void setMatchId(String matchId) { this.matchId = matchId; }
	public void setSeq(long seq) { this.seq = seq; }
	public void setCycle(int cycle) { this.cycle = cycle; }
	public void setInnings(short innings) { this.innings = innings; }
	public void setOverNo(short overNo) { this.overNo = overNo; }
	public void setBallInOver(short ballInOver) { this.ballInOver = ballInOver; }
	public void setLegal(boolean legal) { this.legal = legal; }
	public void setBatter(String batter) { this.batter = batter; }
	public void setBowler(String bowler) { this.bowler = bowler; }
	public void setRunsBat(short runsBat) { this.runsBat = runsBat; }
	public void setExtras(short extras) { this.extras = extras; }
	public void setExtraType(String extraType) { this.extraType = extraType; }
	public void setWicket(boolean wicket) { this.wicket = wicket; }
	public void setWicketKind(String wicketKind) { this.wicketKind = wicketKind; }
	public void setTeamRuns(int teamRuns) { this.teamRuns = teamRuns; }
	public void setTeamWickets(short teamWickets) { this.teamWickets = teamWickets; }
	public void setLegalBalls(short legalBalls) { this.legalBalls = legalBalls; }
	public void setTarget(Integer target) { this.target = target; }
	public void setCommentary(String commentary) { this.commentary = commentary; }
	public void setCommentarySource(String commentarySource) { this.commentarySource = commentarySource; }
	public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

}
