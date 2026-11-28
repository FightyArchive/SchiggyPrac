package net.schiggypvp.practice;

import java.util.UUID;

/** Ein Eintrag im Strafverlauf (Mute oder Ban). */
public final class Punishment {
    public final long id;
    public final UUID target;
    public final String targetName;
    /** MUTE oder BAN. */
    public final String type;
    public final String reason;
    public final String staff;
    public final long start;
    /** Dauer in ms, -1 = permanent. */
    public final long duration;
    /** Optionaler Clip-Link (kann null sein). */
    public final String clip;
    /** IP des Spielers zum Zeitpunkt der Strafe (kann null sein). */
    public final String ip;

    public boolean active = true;
    public String removedBy;
    public long removedAt;

    public Punishment(long id, UUID target, String targetName, String type, String reason, String staff,
                      long start, long duration, String clip, String ip) {
        this.id = id;
        this.target = target;
        this.targetName = targetName;
        this.type = type;
        this.reason = reason;
        this.staff = staff;
        this.start = start;
        this.duration = duration;
        this.clip = clip;
        this.ip = ip;
    }

    public boolean running(long now) { return active && (duration < 0 || now < start + duration); }

    /** Verbleibende Zeit in ms (-1 = permanent). */
    public long remaining(long now) { return duration < 0 ? -1 : Math.max(0, start + duration - now); }
}
