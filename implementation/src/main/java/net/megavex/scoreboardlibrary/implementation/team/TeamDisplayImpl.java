package net.megavex.scoreboardlibrary.implementation.team;

import com.google.common.base.Preconditions;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.format.NamedTextColor;
import net.megavex.scoreboardlibrary.api.team.ScoreboardTeam;
import net.megavex.scoreboardlibrary.api.team.TeamDisplay;
import net.megavex.scoreboardlibrary.api.team.enums.CollisionRule;
import net.megavex.scoreboardlibrary.api.team.enums.NameTagVisibility;
import net.megavex.scoreboardlibrary.implementation.packetAdapter.ImmutableTeamProperties;
import net.megavex.scoreboardlibrary.implementation.packetAdapter.PropertiesPacketType;
import net.megavex.scoreboardlibrary.implementation.packetAdapter.team.EntriesPacketType;
import net.megavex.scoreboardlibrary.implementation.packetAdapter.team.TeamDisplayPacketAdapter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;

import static net.kyori.adventure.text.Component.empty;

public final class TeamDisplayImpl implements TeamDisplay, ImmutableTeamProperties<Component> {
  private final ScoreboardTeamImpl team;
  private final TeamDisplayPacketAdapter packetAdapter;
  public final Set<Player> internalPlayers = new HashSet<>(4);
  private final List<String> entries = new ArrayList<>(4);
  private final List<String> syncedEntries = new ArrayList<>(4);
  private volatile Component displayName = empty(),
      prefix = empty(),
      suffix = empty();
  private volatile boolean friendlyFire, canSeeFriendlyInvisibles;
  private volatile NameTagVisibility nameTagVisibility = NameTagVisibility.ALWAYS;
  private volatile CollisionRule collisionRule = CollisionRule.ALWAYS;
  private volatile NamedTextColor playerColor = null;

  public TeamDisplayImpl(@NotNull ScoreboardTeamImpl team) {
    this.team = team;
    this.packetAdapter = team.packetAdapter().createTeamDisplayAdapter(this);
    packetAdapter.updateTeamPackets();
  }

  @Override
  public @NotNull ScoreboardTeam team() {
    return team;
  }

  @Override
  public @NotNull Collection<String> entries() {
    return Collections.unmodifiableCollection(entries);
  }

  @Override
  public @NotNull Collection<String> syncedEntries() {
    return syncedEntries;
  }

  @Override
  public boolean addEntry(@NotNull String entry) {
    checkClosed();

    if (!entries.contains(entry)) {
      entries.add(entry);
      team.teamManager().taskQueue().add(new TeamManagerTask.AddEntries(this, Collections.singleton(entry)));
      return true;
    }

    return false;
  }

  @Override
  public boolean addEntries(@NotNull Collection<String> entries) {
    checkClosed();

    Set<String> existing = new HashSet<>(this.entries);
    List<String> toAdd = new ArrayList<>(entries);
    toAdd.removeIf(existing::contains);
    if (!toAdd.isEmpty()) {
      this.entries.addAll(toAdd);
      team.teamManager().taskQueue().add(new TeamManagerTask.AddEntries(this, toAdd));
      return true;
    }

    return false;
  }

  @Override
  public boolean removeEntry(@NotNull String entry) {
    checkClosed();

    if (entries.remove(entry)) {
      team.teamManager().taskQueue().add(new TeamManagerTask.RemoveEntries(this, Collections.singleton(entry)));
      return true;
    }

    return false;
  }

  @Override
  public boolean removeEntries(@NotNull Collection<String> entries) {
    checkClosed();

    List<String> toRemove = new ArrayList<>(entries);
    toRemove.retainAll(this.entries);
    if (!toRemove.isEmpty()) {
      this.entries.removeAll(toRemove);
      team.teamManager().taskQueue().add(new TeamManagerTask.RemoveEntries(this, toRemove));
      return true;
    }

    return false;
  }

  @Override
  public @NotNull Component displayName() {
    return displayName;
  }

  @Override
  public @NotNull TeamDisplay displayName(@NotNull ComponentLike displayName) {
    Preconditions.checkNotNull(displayName);
    checkClosed();

    Component component = displayName.asComponent();
    if (!Objects.equals(this.displayName, component)) {
      this.displayName = component;
      scheduleUpdate();
    }

    return this;
  }

  @Override
  public @NotNull Component prefix() {
    return prefix;
  }

  @Override
  public @NotNull TeamDisplay prefix(@NotNull ComponentLike prefix) {
    Preconditions.checkNotNull(prefix);
    checkClosed();

    Component component = prefix.asComponent();
    if (!Objects.equals(this.prefix, component)) {
      this.prefix = component;
      scheduleUpdate();
    }

    return this;
  }

  @Override
  public @NotNull Component suffix() {
    return suffix;
  }

  @Override
  public @NotNull TeamDisplay suffix(@NotNull ComponentLike suffix) {
    Preconditions.checkNotNull(suffix);
    checkClosed();

    Component component = suffix.asComponent();
    if (!Objects.equals(this.suffix, component)) {
      this.suffix = component;
      scheduleUpdate();
    }

    return this;
  }

  @Override
  public boolean friendlyFire() {
    return friendlyFire;
  }

  @Override
  public @NotNull TeamDisplay friendlyFire(boolean friendlyFire) {
    checkClosed();

    if (this.friendlyFire != friendlyFire) {
      this.friendlyFire = friendlyFire;
      scheduleUpdate();
    }

    return this;
  }

  @Override
  public boolean canSeeFriendlyInvisibles() {
    return canSeeFriendlyInvisibles;
  }

  @Override
  public @NotNull TeamDisplay canSeeFriendlyInvisibles(boolean canSeeFriendlyInvisibles) {
    checkClosed();

    if (this.canSeeFriendlyInvisibles != canSeeFriendlyInvisibles) {
      this.canSeeFriendlyInvisibles = canSeeFriendlyInvisibles;
      scheduleUpdate();
    }

    return this;
  }

  @Override
  public @NotNull NameTagVisibility nameTagVisibility() {
    return nameTagVisibility;
  }

  @Override
  public @NotNull TeamDisplay nameTagVisibility(@NotNull NameTagVisibility nameTagVisibility) {
    Preconditions.checkNotNull(nameTagVisibility);
    checkClosed();

    if (!Objects.equals(this.nameTagVisibility, nameTagVisibility)) {
      this.nameTagVisibility = nameTagVisibility;
      scheduleUpdate();
    }

    return this;
  }

  @Override
  public @NotNull CollisionRule collisionRule() {
    return collisionRule;
  }

  @Override
  public @NotNull TeamDisplay collisionRule(@NotNull CollisionRule collisionRule) {
    Preconditions.checkNotNull(collisionRule);
    checkClosed();

    if (!Objects.equals(this.collisionRule, collisionRule)) {
      this.collisionRule = collisionRule;
      scheduleUpdate();
    }

    return this;
  }

  @Override
  public @Nullable NamedTextColor playerColor() {
    return playerColor;
  }

  @Override
  public @NotNull TeamDisplay playerColor(@Nullable NamedTextColor playerColor) {
    checkClosed();

    if (!Objects.equals(this.playerColor, playerColor)) {
      this.playerColor = playerColor;
      scheduleUpdate();
    }

    return this;
  }

  @Override
  public void refresh() {
    checkClosed();
    scheduleUpdate();
  }

  public @NotNull TeamDisplayPacketAdapter packetAdapter() {
    return packetAdapter;
  }

  public void handleUpdateDisplay() {
    packetAdapter.updateTeamPackets();
    packetAdapter().sendProperties(PropertiesPacketType.UPDATE, internalPlayers);
  }

  public void handleAddEntries(@NotNull Collection<String> newEntries) {
    packetAdapter.sendEntries(EntriesPacketType.ADD, internalPlayers, newEntries);
    syncedEntries.addAll(newEntries);
    packetAdapter.updateTeamPackets();
  }

  public void handleRemoveEntries(@NotNull Collection<String> oldEntries) {
    packetAdapter.sendEntries(EntriesPacketType.REMOVE, internalPlayers, oldEntries);
    syncedEntries.removeAll(oldEntries);
    packetAdapter.updateTeamPackets();
  }

  private void scheduleUpdate() {
    Queue<TeamManagerTask> taskQueue = team.teamManager().taskQueue();
    TeamManagerTask lastTask = taskQueue.peek();
    if (lastTask instanceof TeamManagerTask.UpdateTeamDisplay
        && ((TeamManagerTask.UpdateTeamDisplay) lastTask).teamDisplay() == this) {
      return;
    }

    taskQueue.add(new TeamManagerTask.UpdateTeamDisplay(this));
  }

  private void checkClosed() {
    if (!team.isValid()) {
      throw new IllegalStateException("TeamDisplay is closed (team removed or TeamManager closed)");
    }
  }
}
