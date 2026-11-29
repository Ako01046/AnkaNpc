package tr.anka;

import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.configuration.file.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import java.io.*;
import java.util.*;

public class AnkaNPC extends JavaPlugin implements CommandExecutor, TabCompleter, Listener {

    private File npcFile;
    private FileConfiguration npcCfg;
    private final Map<UUID, String> canliNpcler = new HashMap<>();

    @Override
    public void onEnable() {
        dosyaYukle();
        PluginCommand cmd = getCommand("npc");
        if (cmd != null) { cmd.setExecutor(this); cmd.setTabCompleter(this); }
        Bukkit.getPluginManager().registerEvents(this, this);
        npcleriYukle();
        bakisDongusu();
    }

    @Override
    public void onDisable() {
        eskiNpcleriTemizle();
    }

    private void dosyaYukle() {
        npcFile = new File(getDataFolder(), "npcler.yml");
        if (!npcFile.exists()) {
            getDataFolder().mkdirs();
            npcCfg = new YamlConfiguration();
            try { npcCfg.save(npcFile); } catch (IOException ignored) {}
        }
        npcCfg = YamlConfiguration.loadConfiguration(npcFile);
    }

    private void dosyaKaydet() {
        try { npcCfg.save(npcFile); } catch (IOException ignored) {}
    }

    private void eskiNpcleriTemizle() {
        for (UUID u : canliNpcler.keySet()) {
            Entity e = Bukkit.getEntity(u);
            if (e != null) e.remove();
        }
        canliNpcler.clear();
    }

    private void npcleriYukle() {
        eskiNpcleriTemizle();
        if (!npcCfg.contains("npcler")) return;
        for (String id : npcCfg.getConfigurationSection("npcler").getKeys(false)) {
            Location loc = npcCfg.getLocation("npcler." + id + ".konum");
            String isim = npcCfg.getString("npcler." + id + ".isim", "&eNPC");
            String skin = npcCfg.getString("npcler." + id + ".skin", "Steve");
            if (loc != null && loc.getWorld() != null) {
                npcSpawn(id, loc, isim, skin);
            }
        }
    }

    private void npcSpawn(String id, Location loc, String isim, String skin) {
        ArmorStand as = (ArmorStand) loc.getWorld().spawnEntity(loc, EntityType.ARMOR_STAND);
        as.setCustomName(isim.replace("&", "§"));
        as.setCustomNameVisible(true);
        as.setGravity(false);
        as.setBasePlate(false);
        as.setArms(true);
        as.setInvulnerable(true);

        ItemStack kafa = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) kafa.getItemMeta();
        if (meta != null) {
            meta.setOwningPlayer(Bukkit.getOfflinePlayer(skin));
            kafa.setItemMeta(meta);
        }
        as.getEquipment().setHelmet(kafa);
        as.getEquipment().setChestplate(new ItemStack(Material.LEATHER_CHESTPLATE));
        as.getEquipment().setLeggings(new ItemStack(Material.LEATHER_LEGGINGS));
        as.getEquipment().setBoots(new ItemStack(Material.LEATHER_BOOTS));

        canliNpcler.put(as.getUniqueId(), id);
    }

    private void bakisDongusu() {
        new BukkitRunnable() {
            @Override
            public void run() {
                for (UUID u : new ArrayList<>(canliNpcler.keySet())) {
                    Entity e = Bukkit.getEntity(u);
                    if (e == null) continue;
                    Player yakin = null;
                    double mesafe = 8.0;
                    for (Player p : e.getWorld().getPlayers()) {
                        double d = p.getLocation().distance(e.getLocation());
                        if (d < mesafe) { mesafe = d; yakin = p; }
                    }
                    if (yakin != null) {
                        Location bak = e.getLocation().setDirection(yakin.getLocation().toVector().subtract(e.getLocation().toVector()));
                        e.teleport(bak);
                    }
                }
            }
        }.runTaskTimer(this, 10L, 5L);
    }
    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String... args) {
        List<String> a = Arrays.asList(args);
        List<String> liste = new ArrayList<>();
        if (!sender.isOp()) return liste;
        if (a.size() == 1) {
            liste.addAll(List.of("olustur", "sil", "komutekle", "komutsil", "komutlar", "isim", "skin", "tphere", "liste"));
        } else if (a.size() == 2 && !a.get(0).equalsIgnoreCase("liste") && npcCfg.contains("npcler")) {
            liste.addAll(npcCfg.getConfigurationSection("npcler").getKeys(false));
        } else if (a.size() == 3 && a.get(0).equalsIgnoreCase("skin")) {
            for (Player pl : Bukkit.getOnlinePlayers()) liste.add(pl.getName());
        } else if (a.size() == 3 && a.get(0).equalsIgnoreCase("komutekle")) {
            liste.addAll(List.of("bw katil", "warp", "spawn", "konsol:give %oyuncu%"));
        }
        String son = a.get(a.size() - 1).toLowerCase();
        return liste.stream().filter(s -> s.toLowerCase().startsWith(son)).toList();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String... args) {
        if (!(sender instanceof Player p)) return true;
        String prf = "§8[§6AnkaNPC§8] ";
        if (!p.isOp()) { p.sendMessage(prf + "§cYetkin yok!"); return true; }

        List<String> a = Arrays.asList(args);
        if (a.isEmpty()) {
            p.sendMessage(prf + "§e/npc olustur <id> <isim>");
            p.sendMessage(prf + "§e/npc komutekle <id> <komut> §7(Konsol icin: konsol:<komut>)");
            p.sendMessage(prf + "§e/npc komutsil <id> <numara>");
            p.sendMessage(prf + "§e/npc komutlar <id>");
            p.sendMessage(prf + "§e/npc isim <id> <yeni_isim> | skin <id> <oyuncu> | tphere <id> | sil <id> | liste");
            return true;
        }

        String alt = a.get(0).toLowerCase();
        if (alt.equals("olustur") && a.size() >= 3) {
            String id = a.get(1).toLowerCase();
            String isim = String.join(" ", a.subList(2, a.size()));
            npcCfg.set("npcler." + id + ".konum", p.getLocation());
            npcCfg.set("npcler." + id + ".isim", isim);
            npcCfg.set("npcler." + id + ".skin", p.getName());
            npcCfg.set("npcler." + id + ".komutlar", new ArrayList<String>());
            dosyaKaydet();
            npcleriYukle();
            p.sendMessage(prf + "§aNPC olusturuldu! ID: §e" + id);
        } else if (alt.equals("komutekle") && a.size() >= 3) {
            String id = a.get(1).toLowerCase();
            if (!npcCfg.contains("npcler." + id)) { p.sendMessage(prf + "§cNPC bulunamadi!"); return true; }
            String komut = String.join(" ", a.subList(2, a.size()));
            List<String> komutlar = npcCfg.getStringList("npcler." + id + ".komutlar");
            komutlar.add(komut);
            npcCfg.set("npcler." + id + ".komutlar", komutlar);
            dosyaKaydet();
            p.sendMessage(prf + "§aKomut eklendi (#" + komutlar.size() + "): §f/" + komut);
        } else if (alt.equals("komutlar") && a.size() >= 2) {
            String id = a.get(1).toLowerCase();
            List<String> komutlar = npcCfg.getStringList("npcler." + id + ".komutlar");
            p.sendMessage(prf + "§e" + id + " NPC Komutlari:");
            for (int i = 0; i < komutlar.size(); i++) p.sendMessage(" §7" + (i + 1) + ". §f/" + komutlar.get(i));
        } else if (alt.equals("komutsil") && a.size() >= 3) {
            String id = a.get(1).toLowerCase();
            int idx = Integer.parseInt(a.get(2)) - 1;
            List<String> komutlar = npcCfg.getStringList("npcler." + id + ".komutlar");
            if (idx >= 0 && idx < komutlar.size()) {
                String silinen = komutlar.remove(idx);
                npcCfg.set("npcler." + id + ".komutlar", komutlar);
                dosyaKaydet();
                p.sendMessage(prf + "§cKomut silindi: §f/" + silinen);
            }
        } else if (alt.equals("isim") && a.size() >= 3) {
            String id = a.get(1).toLowerCase();
            npcCfg.set("npcler." + id + ".isim", String.join(" ", a.subList(2, a.size())));
            dosyaKaydet(); npcleriYukle(); p.sendMessage(prf + "§aNPC ismi guncellendi!");
        } else if (alt.equals("skin") && a.size() >= 3) {
            String id = a.get(1).toLowerCase();
            npcCfg.set("npcler." + id + ".skin", a.get(2));
            dosyaKaydet(); npcleriYukle(); p.sendMessage(prf + "§aNPC skini guncellendi!");
        } else if (alt.equals("tphere") && a.size() >= 2) {
            String id = a.get(1).toLowerCase();
            npcCfg.set("npcler." + id + ".konum", p.getLocation());
            dosyaKaydet(); npcleriYukle(); p.sendMessage(prf + "§aNPC yanina cekildi!");
        } else if (alt.equals("sil") && a.size() >= 2) {
            String id = a.get(1).toLowerCase();
            npcCfg.set("npcler." + id, null);
            dosyaKaydet(); npcleriYukle(); p.sendMessage(prf + "§cNPC silindi!");
        } else if (alt.equals("liste")) {
            if (!npcCfg.contains("npcler")) { p.sendMessage(prf + "§cKayitli NPC yok."); return true; }
            p.sendMessage(prf + "§eNPC Listesi: §f" + String.join(", ", npcCfg.getConfigurationSection("npcler").getKeys(false)));
        }
        return true;
    }

    @EventHandler
    public void onNpcClick(PlayerInteractEntityEvent e) {
        String id = canliNpcler.get(e.getRightClicked().getUniqueId());
        if (id == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        List<String> komutlar = npcCfg.getStringList("npcler." + id + ".komutlar");
        for (String k : komutlar) {
            String hazir = k.replace("%oyuncu%", p.getName());
            if (hazir.toLowerCase().startsWith("konsol:")) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), hazir.substring(7).trim());
            } else {
                p.performCommand(hazir);
            }
        }
    }

    @EventHandler
    public void onNpcDamage(EntityDamageEvent e) {
        if (canliNpcler.containsKey(e.getEntity().getUniqueId())) e.setCancelled(true);
    }
}
