package net.megavex.scoreboardlibrary.implementation.team;

import com.google.common.base.Preconditions;
import net.megavex.scoreboardlibrary.api.team.ScoreboardTeam;
import net.megavex.scoreboardlibrary.api.team.TeamDisplay;
import net.megavex.scoreboardlibrary.implementation.packetAdapter.PropertiesPacketType;
import net.megavex.scoreboardlibrary.implementation.packetAdapter.team.EntriesPacketType;
import net.megavex.scoreboardlibrary.implementation.packetAdapter.team.TeamsPacketAdapter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.*;

public final class ScoreboardTeamImpl implements ScoreboardTeam {
  private final TeamManagerImpl teamManager;
  private final String name;
  private final TeamsPacketAdapter packetAdapter;

  private final TeamDisplayImpl defaultDisplay;
  public final Map<Player, TeamDisplayImpl> internalDisplayMap = new HashMap<>();
  public final Map<Player, TeamDisplayImpl> apiDisplayMap = new HashMap<>();

  public ScoreboardTeamImpl(@NotNull TeamManagerImpl teamManager, @NotNull String name) {
    this.teamManager = teamManager;
    this.name = name;
    this.packetAdapter = teamManager.scoreboardLibrary().packetAdapter().createTeamPacketAdapter(name);
    this.defaultDisplay = new TeamDisplayImpl(this);
  }

  @Override
  public @NotNull TeamManagerImpl teamManager() {
    return teamManager;
  }

  @Override
  public @NotNull String name() {
    return name;
  }

  @Override
  public @NotNull TeamDisplayImpl defaultDisplay() {
    return defaultDisplay;
  }

  @Override
  public @NotNull TeamDisplay display(@NotNull Player player) {
    Preconditions.checkNotNull(player);

    if (!teamManager.players().contains(player)) {
      throw new IllegalArgumentException("player not in TeamManager");
    }

    return apiDisplayMap.getOrDefault(player, defaultDisplay);
  }

  @Override
  public void display(@NotNull Player player, @NotNull TeamDisplay teamDisplay) {
    Preconditions.checkNotNull(player);
    Preconditions.checkNotNull(teamDisplay);
    checkClosed();

    if (!teamManager.players().contains(player)) {
      throw new IllegalArgumentException("player not in TeamManager");
    }

    if (teamDisplay.team() != this || !(teamDisplay instanceof TeamDisplayImpl)) {
      throw new IllegalArgumentException("invalid TeamDisplay");
    }

    TeamDisplayImpl oldTeamDisplay = Objects.requireNonNull(apiDisplayMap.put(player, (TeamDisplayImpl) teamDisplay));
    if (oldTeamDisplay == teamDisplay) {
      return;
    }

    teamManager.taskQueue()
        .add(new TeamManagerTask.ChangeTeamDisplay(player, this, oldTeamDisplay, (TeamDisplayImpl) teamDisplay));
  }

  @Override
  public @NotNull TeamDisplay createDisplay() {
    return new TeamDisplayImpl(this);
  }

  public @NotNull TeamsPacketAdapter packetAdapter() {
    return packetAdapter;
  }

  public void addPlayer(@NotNull Player player) {
    TeamDisplayImpl teamDisplay = internalDisplayMap.computeIfAbsent(player, i -> defaultDisplay);
    if (teamDisplay.internalPlayers.add(player)) {
      teamDisplay.packetAdapter().sendProperties(PropertiesPacketType.CREATE, Collections.singleton(player));
    }
  }

  public void removePlayer(@NotNull Player player) {
    TeamDisplayImpl teamDisplay = internalDisplayMap.remove(player);
    if (teamDisplay != null && teamDisplay.internalPlayers.remove(player)) {
      teamDisplay.packetAdapter().removeTeam(Collections.singleton(player));
    }
  }

  public void changeTeamDisplay(@NotNull Player player, @NotNull TeamDisplayImpl oldTeamDisplay,
      @NotNull TeamDisplayImpl newTeamDisplay) {
    if (!oldTeamDisplay.internalPlayers.remove(player)) {
      return;
    }

    newTeamDisplay.internalPlayers.add(player);

    Collection<Player> singleton = Collections.singleton(player);
    newTeamDisplay.packetAdapter().sendProperties(PropertiesPacketType.UPDATE, singleton);

    Collection<String> oldEntries = oldTeamDisplay.syncedEntries();
    Collection<String> newEntries = newTeamDisplay.syncedEntries();

    if (oldEntries.isEmpty()) {
      newTeamDisplay.packetAdapter().sendEntries(EntriesPacketType.ADD, singleton, newEntries);
      return;
    }

    List<String> entries = new ArrayList<>(oldEntries);
    entries.removeAll(newEntries);
    if (!entries.isEmpty()) {
      newTeamDisplay.packetAdapter().sendEntries(EntriesPacketType.REMOVE, singleton, entries);
    }

    entries = new ArrayList<>(newEntries);
    entries.removeAll(oldEntries);
    if (!entries.isEmpty()) {
      newTeamDisplay.packetAdapter().sendEntries(EntriesPacketType.ADD, singleton, entries);
    }
  }

  public boolean isValid() {
    return !teamManager.closed() && teamManager.teams.get(name) == this;
  }

  private void checkClosed() {
    if (!isValid()) {
      throw new IllegalStateException("ScoreboardTeam is closed (removed or TeamManager closed)");
    }
  }
}
