package net.schiggypvp.practice;

import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * SchiggyPractice - Practice-, Duel-, Party- und Sus-System fuer SchiggyPVP.
 * Alle Manager sind hier verdrahtet, damit dein SchiggyCore sie einfach ansprechen kann:
 *   SchiggyPractice.get().practice().enter(player);
 */
public final class SchiggyPractice extends JavaPlugin {
    private static SchiggyPractice instance;

    private DataStore data;
    private StateManager state;
    private RankService ranks;
    private StatsManager stats;
    private KitManager kits;
    private ArenaManager arenas;
    private PartyManager parties;
    private DuelManager duels;
    private QueueManager queue;
    private PracticeManager practice;
    private KitEditor editor;
    private Menus menus;
    private SusManager sus;
    private NpcManager npcs;
    private BoardService board;
    private PunishmentManager punishments;
    private VanishManager vanish;

    public static SchiggyPractice get() { return instance; }

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        Keys.init(this);

        data = new DataStore(this);
        state = new StateManager();
        ranks = new RankService(this);
        stats = new StatsManager(this);
        kits = new KitManager(this);
        arenas = new ArenaManager(this);
        parties = new PartyManager(this);
        duels = new DuelManager(this);
        queue = new QueueManager(this);
        practice = new PracticeManager(this);
        editor = new KitEditor(this);
        menus = new Menus(this);
        sus = new SusManager(this);
        npcs = new NpcManager(this);
        board = new BoardService(this);
        punishments = new PunishmentManager(this);
        vanish = new VanishManager(this);

        var pm = Bukkit.getPluginManager();
        pm.registerEvents(new ConnectionListener(this), this);
        pm.registerEvents(new CombatListener(this), this);
        pm.registerEvents(new WorldListener(this), this);
        pm.registerEvents(new ItemListener(this), this);
        pm.registerEvents(new ChatListener(this), this);
        pm.registerEvents(new SusChecks(this), this);
        pm.registerEvents(new PunishmentListener(this), this);
        pm.registerEvents(npcs, this);

        StaffCommands staff = new StaffCommands(this);
        for (String name : new String[]{"gmc", "gms", "gmsp", "vanish", "tp", "tphere", "punish", "unpunish", "banlogs"}) {
            PluginCommand pc = getCommand(name);
            if (pc != null) {
                pc.setExecutor(staff);
                pc.setTabCompleter(staff);
            }
        }

        Commands cmds = new Commands(this);
        for (String name : new String[]{"prac", "duel", "queue", "spectate", "party", "pc", "kit", "kiteditor",
                "arena", "spawn", "setspawn", "sus", "susflag", "susclear", "susalerts", "snpc", "stats",
                "leaderboard", "schiggy"}) {
            PluginCommand pc = getCommand(name);
            if (pc != null) {
                pc.setExecutor(cmds);
                pc.setTabCompleter(cmds);
            }
        }

        // Scoreboard jede Sekunde, Tab alle 5 Sekunden, Stats alle 5 Minuten speichern
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) board.update(p);
        }, 20L, 20L);
        Bukkit.getScheduler().runTaskTimer(this, board::refreshTab, 100L, 100L);
        Bukkit.getScheduler().runTaskTimer(this, stats::saveAsync, 6000L, 6000L);

        // Falls per /reload geladen: vorhandene Spieler einrichten
        for (Player p : Bukkit.getOnlinePlayers()) {
            board.create(p);
            if (getConfig().getBoolean("lobby.reset-on-join", true)) {
                StateManager.reset(p);
                LobbyItems.lobby(p);
            }
        }
        getLogger().info("SchiggyPractice aktiv. Kits: " + kits.all().size() + ", Arenen: " + arenas.all().size());
    }

    @Override
    public void onDisable() {
        if (duels != null) duels.shutdown();
        if (practice != null) practice.shutdown();
        if (state != null) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (state.hasSnapshot(p)) state.restore(p);
            }
        }
        if (stats != null) stats.save();
    }

    public DataStore data() { return data; }
    public StateManager state() { return state; }
    public RankService ranks() { return ranks; }
    public StatsManager stats() { return stats; }
    public KitManager kits() { return kits; }
    public ArenaManager arenas() { return arenas; }
    public PartyManager parties() { return parties; }
    public DuelManager duels() { return duels; }
    public QueueManager queue() { return queue; }
    public PracticeManager practice() { return practice; }
    public KitEditor editor() { return editor; }
    public Menus menus() { return menus; }
    public SusManager sus() { return sus; }
    public NpcManager npcs() { return npcs; }
    public BoardService board() { return board; }
    public PunishmentManager punishments() { return punishments; }
    public VanishManager vanish() { return vanish; }
}
