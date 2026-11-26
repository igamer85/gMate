package live.elitecraft.gmate.core.model;

public class SmpStatEntry {
  public final String serverId, serverName, balance;
  public final double playtimeMinutes;
  public final int smpKills;

  public SmpStatEntry(String serverId, String serverName, double playtimeMinutes, int smpKills, String balance) {
    this.serverId = serverId == null ? "" : serverId;
    this.serverName = (serverName == null || serverName.isBlank()) ? this.serverId : serverName;
    this.playtimeMinutes = Math.max(0.0, playtimeMinutes);
    this.smpKills = Math.max(0, smpKills);
    this.balance = balance == null ? "" : balance.trim();
  }
}
