package net.schiggypvp.practice;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

public final class Kit {
    public final String name;
    public String display;
    public Material icon = Material.IRON_SWORD;

    /** mctiers, subtiers oder custom. */
    public String category = "custom";
    public String description = "";

    /** Wo das Kit benutzt werden kann. */
    public boolean duel = true;
    public boolean practice = false;
    public boolean ranked = true;
    public boolean editable = true;

    /** Regeln. */
    public boolean build = false;       // Bloecke platzieren/abbauen (nur in Arena)
    public boolean hunger = false;      // Hunger an
    public boolean regen = true;        // natuerliche Regeneration
    public boolean noDamage = false;    // Sumo: kein Schaden, nur Knockback
    public boolean waterDeath = false;  // Wasser = Tod (Sumo)

    /** 41 Slots: Inventar + Ruestung + Offhand. */
    public ItemStack[] contents = new ItemStack[41];

    public Kit(String name) {
        this.name = name;
        this.display = "<white>" + name;
    }
}
