package com.example.customforge;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Container;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TextDisplay;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.enchantment.PrepareItemEnchantEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.entity.VillagerAcquireTradeEvent;
import org.bukkit.event.entity.VillagerCareerChangeEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.inventory.PrepareGrindstoneEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.LootGenerateEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.GrindstoneInventory;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantRecipe;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

/**
 * CustomForgePlugin v1.0.0 - Paper 26.3 (Java 25)
 *
 * v5 통합 마스터 기획서 3단계 구현체:
 * 1. 기본 도구 대장장이 주민 + TextDisplay 홀로그램 "대장장이 NPC"
 * 2. 바닐라 인챈트 4중 차단 (인챈트 테이블 / 모루 합성 / 사서 거래 / 탐험 보상 정화 & 뽑기권 전환)
 * 3. 4계열(도구/무기/방어구/낚싯대) 1/3 비용 확정형 강화 (0~+10) + 하락 방지권(18,000원)
 * 4. 대장간 각인 뽑기 (10회 영웅 / 30회 전설 천장, 2번 슬롯 해금, 유지/교체 보호)
 * 5. MegaFish 연동 PDC 키 완벽 공유 (gacha_ticket, rod_big_bonus, rod_rare_bonus, rod_legendary_mult, rod_twin_chance)
 */
public final class CustomForgePlugin extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {

    private static final long AUTOSAVE_INTERVAL_TICKS = 1_200L;
    private static final long ARMOR_SYNC_INTERVAL_TICKS = 20L;
    private static final long SECOND_CHANCE_COOLDOWN_MS = 300_000L;

    // NPC 식별 키
    private NamespacedKey npcTagKey;
    private NamespacedKey npcLabelOwnerKey;

    // 아이템 · 티켓 PDC 키 (plugin name = CustomForge -> namespace = customforge)
    private NamespacedKey forgeTicketKey;
    private NamespacedKey protectTicketKey;
    private NamespacedKey forgeManagedKey;
    private NamespacedKey forgeUidKey;
    private NamespacedKey enhanceLevelKey;
    private NamespacedKey imprint1Key;
    private NamespacedKey imprint2Key;
    private NamespacedKey slot2UnlockedKey;

    // MegaFish 공유 낚싯대 PDC 키
    private NamespacedKey rodBigBonusKey;
    private NamespacedKey rodRareBonusKey;
    private NamespacedKey rodLegendaryMultKey;
    private NamespacedKey rodTwinChanceKey;

    // 발사체(화살/삼지창) 추적용 키
    private NamespacedKey arrowLevelKey;
    private NamespacedKey arrowImprint1Key;
    private NamespacedKey arrowImprint2Key;

    // 플레이어 transient AttributeModifier 키
    private NamespacedKey modHealthKey;
    private NamespacedKey modSpeedKey;

    // 전역 설정
    private boolean requireVault = true;
    private boolean useVaultFormat = false;
    private String currencyUnit = "원";
    private long internalStartingBalance = 5_000L;

    private boolean allowUserCommand = false;
    private String npcProfessionName = "TOOLSMITH";
    private String npcDisplayName = "대장장이";
    private String npcSubtitle = "우클릭으로 강화 · 각인 열기";

    private boolean blockEnchantTable = true;
    private boolean blockAnvilEnchant = true;
    private boolean blockLibrarianBooks = true;
    private boolean convertLootBooks = true;
    private boolean stripVanillaGear = true;

    private long protectTicketPrice = 18_000L;
    private long gachaCostMoney = 5_000L;
    private int gachaCostLevels = 1;
    private long slot2UnlockPrice = 15_000L;
    private int pityEpicLimit = 10;
    private int pityLegendaryLimit = 30;
    private double chanceCommon = 0.55;
    private double chanceRare = 0.30;
    private double chanceEpic = 0.12;
    private double chanceLegendary = 0.03;

    // 런타임 상태
    private boolean usingVault = false;
    private boolean initialized = false;
    private boolean dataDirty = false;

    private final Map<Integer, LevelRule> levelRules = new HashMap<>();
    private final Map<Material, Material> smeltMap = new EnumMap<>(Material.class);
    private final Map<UUID, Long> internalBalances = new HashMap<>();
    private final Map<UUID, PityData> pityMap = new HashMap<>();

    private final Map<UUID, Integer> selectedSlots = new HashMap<>();
    private final Map<UUID, Boolean> protectToggleMap = new HashMap<>();
    private final Map<UUID, PendingGacha> pendingGachaMap = new HashMap<>();
    private final Map<UUID, BlockFace> playerLastFace = new HashMap<>();
    private final Map<UUID, Long> secondChanceCooldowns = new HashMap<>();
    private final Set<UUID> activeAreaMiners = new HashSet<>();

    private File dataFile;
    private FileConfiguration dataConfig;
    private BukkitTask saveTask;
    private BukkitTask armorTask;

    // =========================================================================
    // 플러그인 생명주기
    // =========================================================================

    @Override
    public void onEnable() {
        npcTagKey = new NamespacedKey(this, "forge_npc");
        npcLabelOwnerKey = new NamespacedKey(this, "forge_npc_label_owner");

        forgeTicketKey = new NamespacedKey(this, "gacha_ticket");
        protectTicketKey = new NamespacedKey(this, "protect_ticket");
        forgeManagedKey = new NamespacedKey(this, "forge_managed");
        forgeUidKey = new NamespacedKey(this, "forge_uid");
        enhanceLevelKey = new NamespacedKey(this, "enhance_level");
        imprint1Key = new NamespacedKey(this, "imprint_1");
        imprint2Key = new NamespacedKey(this, "imprint_2");
        slot2UnlockedKey = new NamespacedKey(this, "slot2_unlocked");

        rodBigBonusKey = new NamespacedKey(this, "rod_big_bonus");
        rodRareBonusKey = new NamespacedKey(this, "rod_rare_bonus");
        rodLegendaryMultKey = new NamespacedKey(this, "rod_legendary_mult");
        rodTwinChanceKey = new NamespacedKey(this, "rod_twin_chance");

        arrowLevelKey = new NamespacedKey(this, "arrow_level");
        arrowImprint1Key = new NamespacedKey(this, "arrow_imp1");
        arrowImprint2Key = new NamespacedKey(this, "arrow_imp2");

        modHealthKey = new NamespacedKey(this, "armor_bonus_health");
        modSpeedKey = new NamespacedKey(this, "armor_bonus_speed");

        saveDefaultConfig();
        loadSettings();
        loadLevelRules();
        buildSmeltMap();

        usingVault = setupEconomy();
        if (!usingVault && requireVault) {
            getLogger().severe("============================================================");
            getLogger().severe("Vault(또는 VaultUnlocked)와 경제 플러그인(EssentialsX)을 찾지 못했습니다!");
            getLogger().severe("자체 화폐로 임시 테스트하려면 config.yml의 economy.require-vault: false로 변경하세요.");
            getLogger().severe("============================================================");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        if (!usingVault) {
            getLogger().warning("Vault 미연동 상태입니다. 자체 화폐(data.yml) 모드로 동작합니다.");
        }

        loadDataFile();

        getServer().getPluginManager().registerEvents(this, this);
        bindCommand("forge");
        bindCommand("forgenpc");
        bindCommand("forgeadmin");

        saveTask = Bukkit.getScheduler().runTaskTimer(
                this, this::saveIfDirty, AUTOSAVE_INTERVAL_TICKS, AUTOSAVE_INTERVAL_TICKS
        );
        armorTask = Bukkit.getScheduler().runTaskTimer(
                this, this::syncAllPlayersArmorModifiers, ARMOR_SYNC_INTERVAL_TICKS, ARMOR_SYNC_INTERVAL_TICKS
        );

        initialized = true;
        String ecoLabel = usingVault ? ("Vault → " + VaultEconomyBridge.getProviderName()) : "자체 화폐(data.yml)";
        getLogger().info("CustomForge v1.0.0 활성화 완료! 경제: " + ecoLabel
                + " | 바닐라 인챈트 4중 차단: ON | 하락 방지권: " + formatMoney(protectTicketPrice));
    }

    @Override
    public void onDisable() {
        if (saveTask != null) {
            saveTask.cancel();
            saveTask = null;
        }
        if (armorTask != null) {
            armorTask.cancel();
            armorTask = null;
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            clearArmorModifiers(p);
        }
        pendingGachaMap.clear();
        activeAreaMiners.clear();
        if (initialized) {
            saveDataNow();
            initialized = false;
        }
        if (usingVault) {
            VaultEconomyBridge.reset();
            usingVault = false;
        }
        getLogger().info("CustomForge가 안전하게 종료되었습니다.");
    }

    private void bindCommand(String name) {
        var cmd = getCommand(name);
        if (cmd == null) {
            getLogger().warning("plugin.yml에서 명령어 '" + name + "'을(를) 찾을 수 없습니다.");
            return;
        }
        cmd.setExecutor(this);
        cmd.setTabCompleter(this);
    }

    // =========================================================================
    // Vault / VaultUnlocked 경제 브리지
    // =========================================================================

    private boolean setupEconomy() {
        try {
            Class.forName("net.milkbowl.vault.economy.Economy", false, getClass().getClassLoader());
        } catch (ClassNotFoundException | NoClassDefFoundError e) {
            return false;
        }
        return VaultEconomyBridge.hook();
    }

    private String getEconomyName() {
        return usingVault ? VaultEconomyBridge.getProviderName() : "자체 화폐 (Vault 미연동)";
    }

    private double getBalance(OfflinePlayer player) {
        if (usingVault) return VaultEconomyBridge.getBalance(player);
        return internalBalances.computeIfAbsent(player.getUniqueId(), ignored -> {
            dataDirty = true;
            return internalStartingBalance;
        });
    }

    private EconomyResult withdraw(OfflinePlayer player, double amount) {
        if (!Double.isFinite(amount) || amount < 0.0) {
            return new EconomyResult(false, "잘못된 금액입니다.");
        }
        if (usingVault) return VaultEconomyBridge.withdraw(player, amount);
        long cost = Math.round(amount);
        long cur = Math.round(getBalance(player));
        if (cur < cost) return new EconomyResult(false, "잔고가 부족합니다.");
        internalBalances.put(player.getUniqueId(), cur - cost);
        dataDirty = true;
        return new EconomyResult(true, "");
    }

    private EconomyResult deposit(OfflinePlayer player, double amount) {
        if (!Double.isFinite(amount) || amount < 0.0) {
            return new EconomyResult(false, "잘못된 입금 금액입니다.");
        }
        if (usingVault) return VaultEconomyBridge.deposit(player, amount);
        long gain = Math.round(amount);
        long cur = Math.round(getBalance(player));
        long upd = (gain > 0L && cur > Long.MAX_VALUE - gain) ? Long.MAX_VALUE : (cur + gain);
        internalBalances.put(player.getUniqueId(), upd);
        dataDirty = true;
        return new EconomyResult(true, "");
    }

    private record EconomyResult(boolean success, String errorMessage) {
    }

    private static final class VaultEconomyBridge {
        private static net.milkbowl.vault.economy.Economy economy;

        private VaultEconomyBridge() {
        }

        static boolean hook() {
            RegisteredServiceProvider<net.milkbowl.vault.economy.Economy> rsp =
                    Bukkit.getServicesManager().getRegistration(net.milkbowl.vault.economy.Economy.class);
            if (rsp == null) {
                economy = null;
                return false;
            }
            economy = rsp.getProvider();
            return economy != null;
        }

        static void reset() {
            economy = null;
        }

        static String getProviderName() {
            return (economy != null && economy.getName() != null) ? economy.getName() : "Vault Economy";
        }

        static double getBalance(OfflinePlayer player) {
            return Math.max(0.0, economy.getBalance(player));
        }

        static String format(double amount) {
            return economy.format(amount);
        }

        static EconomyResult withdraw(OfflinePlayer player, double amount) {
            net.milkbowl.vault.economy.EconomyResponse res = economy.withdrawPlayer(player, amount);
            String msg = (res.errorMessage != null && !res.errorMessage.isBlank()) ? res.errorMessage : "출금 실패";
            return new EconomyResult(res.transactionSuccess(), msg);
        }

        static EconomyResult deposit(OfflinePlayer player, double amount) {
            net.milkbowl.vault.economy.EconomyResponse res = economy.depositPlayer(player, amount);
            String msg = (res.errorMessage != null && !res.errorMessage.isBlank()) ? res.errorMessage : "입금 실패";
            return new EconomyResult(res.transactionSuccess(), msg);
        }
    }

    // =========================================================================
    // 설정 & 데이터 로드 / 저장
    // =========================================================================

    private void loadSettings() {
        FileConfiguration cfg = getConfig();
        requireVault = cfg.getBoolean("economy.require-vault", true);
        useVaultFormat = cfg.getBoolean("currency.use-vault-format", false);
        currencyUnit = cfg.getString("currency.unit", "원");
        internalStartingBalance = Math.max(0L, cfg.getLong("currency.internal-starting-balance", 5_000L));

        allowUserCommand = cfg.getBoolean("npc.allow-user-command", false);
        npcProfessionName = cfg.getString("npc.profession", "TOOLSMITH");
        npcDisplayName = cfg.getString("npc.display-name", "대장장이");
        npcSubtitle = cfg.getString("npc.subtitle", "우클릭으로 강화 · 각인 열기");

        blockEnchantTable = cfg.getBoolean("vanilla-block.block-enchanting-table", true);
        blockAnvilEnchant = cfg.getBoolean("vanilla-block.block-anvil-enchant", true);
        blockLibrarianBooks = cfg.getBoolean("vanilla-block.block-librarian-books", true);
        convertLootBooks = cfg.getBoolean("vanilla-block.convert-loot-books-to-tickets", true);
        stripVanillaGear = cfg.getBoolean("vanilla-block.strip-vanilla-enchant-gear", true);

        protectTicketPrice = Math.max(0L, cfg.getLong("forge.protect-ticket-price", 18_000L));
        gachaCostMoney = Math.max(0L, cfg.getLong("forge.gacha-cost-money", 5_000L));
        gachaCostLevels = Math.max(0, cfg.getInt("forge.gacha-cost-levels", 1));
        slot2UnlockPrice = Math.max(0L, cfg.getLong("forge.slot2-unlock-price", 15_000L));
        pityEpicLimit = Math.max(1, cfg.getInt("forge.pity-epic-limit", 10));
        pityLegendaryLimit = Math.max(pityEpicLimit, cfg.getInt("forge.pity-legendary-limit", 30));
        chanceCommon = clamp(cfg.getDouble("forge.chance-common", 0.55), 0.0, 1.0);
        chanceRare = clamp(cfg.getDouble("forge.chance-rare", 0.30), 0.0, 1.0);
        chanceEpic = clamp(cfg.getDouble("forge.chance-epic", 0.12), 0.0, 1.0);
        chanceLegendary = clamp(cfg.getDouble("forge.chance-legendary", 0.03), 0.0, 1.0);
    }

    private void loadLevelRules() {
        levelRules.clear();
        levelRules.put(1, new LevelRule(1, 1_500L, 0.90, 0.10, 0.00));
        levelRules.put(2, new LevelRule(2, 3_000L, 0.90, 0.10, 0.00));
        levelRules.put(3, new LevelRule(3, 6_000L, 0.90, 0.10, 0.00));
        levelRules.put(4, new LevelRule(4, 12_000L, 0.70, 0.30, 0.00));
        levelRules.put(5, new LevelRule(5, 20_000L, 0.60, 0.30, 0.10));
        levelRules.put(6, new LevelRule(6, 35_000L, 0.45, 0.35, 0.20));
        levelRules.put(7, new LevelRule(7, 55_000L, 0.35, 0.35, 0.30));
        levelRules.put(8, new LevelRule(8, 85_000L, 0.35, 0.35, 0.30));
        levelRules.put(9, new LevelRule(9, 135_000L, 0.25, 0.40, 0.35));
        levelRules.put(10, new LevelRule(10, 200_000L, 0.15, 0.45, 0.40));

        ConfigurationSection sec = getConfig().getConfigurationSection("enhance-levels");
        if (sec != null) {
            for (int lvl = 1; lvl <= 10; lvl++) {
                ConfigurationSection s = sec.getConfigurationSection(String.valueOf(lvl));
                if (s == null) continue;
                LevelRule def = levelRules.get(lvl);
                long cost = Math.max(0L, s.getLong("cost", def.cost));
                double suc = clamp(s.getDouble("success", def.success), 0.0, 1.0);
                double keep = clamp(s.getDouble("keep", def.keep), 0.0, 1.0);
                double down = clamp(s.getDouble("down", def.down), 0.0, 1.0);
                levelRules.put(lvl, new LevelRule(lvl, cost, suc, keep, down));
            }
        }
    }

    private void buildSmeltMap() {
        smeltMap.clear();
        // 광석·돌·모래·점토 중심 안전한 자동 제련 목록 (목재는 숯 변환 방지를 위해 제외!)
        smeltMap.put(Material.RAW_IRON, Material.IRON_INGOT);
        smeltMap.put(Material.RAW_GOLD, Material.GOLD_INGOT);
        smeltMap.put(Material.RAW_COPPER, Material.COPPER_INGOT);
        smeltMap.put(Material.IRON_ORE, Material.IRON_INGOT);
        smeltMap.put(Material.DEEPSLATE_IRON_ORE, Material.IRON_INGOT);
        smeltMap.put(Material.GOLD_ORE, Material.GOLD_INGOT);
        smeltMap.put(Material.DEEPSLATE_GOLD_ORE, Material.GOLD_INGOT);
        smeltMap.put(Material.COPPER_ORE, Material.COPPER_INGOT);
        smeltMap.put(Material.DEEPSLATE_COPPER_ORE, Material.COPPER_INGOT);
        smeltMap.put(Material.ANCIENT_DEBRIS, Material.NETHERITE_SCRAP);
        smeltMap.put(Material.COBBLESTONE, Material.STONE);
        smeltMap.put(Material.COBBLED_DEEPSLATE, Material.DEEPSLATE);
        smeltMap.put(Material.SAND, Material.GLASS);
        smeltMap.put(Material.RED_SAND, Material.GLASS);
        smeltMap.put(Material.CLAY_BALL, Material.BRICK);
        smeltMap.put(Material.NETHERRACK, Material.NETHER_BRICK);
        smeltMap.put(Material.WET_SPONGE, Material.SPONGE);

        // 혹시 다른 광석 화로 레시피가 있으면 안전하게 보충
        Iterator<Recipe> it = Bukkit.recipeIterator();
        while (it.hasNext()) {
            Recipe recipe = it.next();
            if (recipe instanceof FurnaceRecipe fr) {
                ItemStack res = fr.getResult();
                if (res.getType().isAir()) continue;
                RecipeChoice choice = fr.getInputChoice();
                if (choice instanceof RecipeChoice.MaterialChoice mc) {
                    for (Material mat : mc.getChoices()) {
                        if (mat.name().endsWith("_ORE") || mat.name().startsWith("RAW_")) {
                            smeltMap.putIfAbsent(mat, res.getType());
                        }
                    }
                }
            }
        }
    }

    private void loadDataFile() {
        dataFile = new File(getDataFolder(), "data.yml");
        if (!dataFile.exists()) {
            try {
                File parent = dataFile.getParentFile();
                if (parent != null && !parent.exists() && !parent.mkdirs()) {
                    getLogger().warning("데이터 폴더 생성 실패: " + parent.getPath());
                }
                if (!dataFile.createNewFile()) {
                    getLogger().warning("data.yml 생성을 건너뛰었습니다.");
                }
            } catch (IOException e) {
                getLogger().log(Level.SEVERE, "data.yml 생성 중 오류 발생", e);
            }
        }

        dataConfig = YamlConfiguration.loadConfiguration(dataFile);
        internalBalances.clear();
        if (!usingVault) {
            ConfigurationSection bSec = dataConfig.getConfigurationSection("balances");
            if (bSec != null) {
                for (String key : bSec.getKeys(false)) {
                    try {
                        internalBalances.put(UUID.fromString(key), Math.max(0L, bSec.getLong(key, 0L)));
                    } catch (IllegalArgumentException ignored) {
                    }
                }
            }
        }

        pityMap.clear();
        ConfigurationSection pSec = dataConfig.getConfigurationSection("pity");
        if (pSec != null) {
            for (String key : pSec.getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(key);
                    int epic = Math.max(0, pSec.getInt(key + ".epic", 0));
                    int leg = Math.max(0, pSec.getInt(key + ".legendary", 0));
                    int total = Math.max(0, pSec.getInt(key + ".total", 0));
                    pityMap.put(uuid, new PityData(epic, leg, total));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
    }

    private void saveIfDirty() {
        if (dataDirty) saveDataNow();
    }

    private void saveDataNow() {
        if (dataConfig == null || dataFile == null) return;
        if (!usingVault) {
            dataConfig.set("balances", null);
            for (Map.Entry<UUID, Long> e : internalBalances.entrySet()) {
                dataConfig.set("balances." + e.getKey(), e.getValue());
            }
        }
        dataConfig.set("pity", null);
        for (Map.Entry<UUID, PityData> e : pityMap.entrySet()) {
            String path = "pity." + e.getKey();
            dataConfig.set(path + ".epic", e.getValue().epicCount);
            dataConfig.set(path + ".legendary", e.getValue().legendaryCount);
            dataConfig.set(path + ".total", e.getValue().totalRolls);
        }
        try {
            dataConfig.save(dataFile);
            dataDirty = false;
        } catch (IOException e) {
            getLogger().log(Level.SEVERE, "data.yml 저장 중 오류 발생", e);
        }
    }

    private PityData getPity(UUID uuid) {
        return pityMap.computeIfAbsent(uuid, ignored -> new PityData(0, 0, 0));
    }

    // =========================================================================
    // 바닐라 인챈트 4중 차단 + 탐험 보상 뽑기권 전환
    // =========================================================================

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEnchantTableClick(PlayerInteractEvent event) {
        if (event.getAction() == Action.LEFT_CLICK_BLOCK && event.getClickedBlock() != null) {
            playerLastFace.put(event.getPlayer().getUniqueId(), event.getBlockFace());
            return;
        }
        if (!blockEnchantTable) return;
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK
                && event.getClickedBlock() != null
                && event.getClickedBlock().getType() == Material.ENCHANTING_TABLE
                && !event.getPlayer().isSneaking()) {
            event.setCancelled(true);
            notifyVanillaBlocked(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPrepareEnchant(PrepareItemEnchantEvent event) {
        if (!blockEnchantTable) return;
        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEnchantItem(EnchantItemEvent event) {
        if (!blockEnchantTable) return;
        event.setCancelled(true);
        notifyVanillaBlocked(event.getEnchanter());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepareAnvil(PrepareAnvilEvent event) {
        if (!blockAnvilEnchant) return;
        AnvilInventory inv = event.getInventory();
        ItemStack first = inv.getItem(0);
        ItemStack second = inv.getItem(1);

        // 인챈트 책 결합 차단
        if (second != null && second.getType() == Material.ENCHANTED_BOOK) {
            event.setResult(null);
            return;
        }
        // 두 번째 칸에 인챈트/강화 장비 합성 차단 (일반 재료 수리 및 이름 변경만 허용)
        if (second != null && !second.getType().isAir()
                && (!second.getEnchantments().isEmpty() || isForgedItem(second))) {
            event.setResult(null);
            return;
        }
        // 첫 번째 칸이 일반 바닐라 인챈트 장비인 경우, 결합 결과에서도 정화
        if (first != null && !first.getType().isAir() && !isForgedItem(first) && !first.getEnchantments().isEmpty()) {
            ItemStack res = event.getResult();
            if (res != null && !res.getType().isAir() && !res.getEnchantments().isEmpty()) {
                event.setResult(stripEnchants(res));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepareGrindstone(PrepareGrindstoneEvent event) {
        GrindstoneInventory inv = event.getInventory();
        ItemStack upper = inv.getItem(0);
        ItemStack lower = inv.getItem(1);
        if (isForgedItem(upper) || isForgedItem(lower)) {
            event.setResult(null);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onVillagerAcquireTrade(VillagerAcquireTradeEvent event) {
        if (!blockLibrarianBooks) return;
        MerchantRecipe recipe = event.getRecipe();
        ItemStack result = recipe.getResult();
        if (result.getType() == Material.ENCHANTED_BOOK) {
            event.setCancelled(true);
            return;
        }
        if (stripVanillaGear && !isForgedItem(result) && !result.getEnchantments().isEmpty()) {
            event.setRecipe(copyRecipeWithResult(recipe, stripEnchants(result)));
        }
    }

    private void sanitizeVillagerTrades(Villager villager) {
        if (!blockLibrarianBooks) return;
        List<MerchantRecipe> recipes = villager.getRecipes();
        List<MerchantRecipe> cleaned = new ArrayList<>();
        boolean changed = false;
        for (MerchantRecipe r : recipes) {
            ItemStack res = r.getResult();
            if (res.getType() == Material.ENCHANTED_BOOK) {
                changed = true;
                continue;
            }
            if (stripVanillaGear && !isForgedItem(res) && !res.getEnchantments().isEmpty()) {
                cleaned.add(copyRecipeWithResult(r, stripEnchants(res)));
                changed = true;
            } else {
                cleaned.add(r);
            }
        }
        if (changed) {
            villager.setRecipes(cleaned);
        }
    }

    private MerchantRecipe copyRecipeWithResult(MerchantRecipe old, ItemStack newResult) {
        MerchantRecipe copy = new MerchantRecipe(
                newResult,
                old.getUses(),
                old.getMaxUses(),
                old.hasExperienceReward(),
                old.getVillagerExperience(),
                old.getPriceMultiplier()
        );
        copy.setIngredients(old.getIngredients());
        return copy;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLootGenerate(LootGenerateEvent event) {
        List<ItemStack> loot = event.getLoot();
        for (int i = 0; i < loot.size(); i++) {
            ItemStack stack = loot.get(i);
            if (stack == null || stack.getType().isAir()) continue;
            if (convertLootBooks && stack.getType() == Material.ENCHANTED_BOOK) {
                loot.set(i, createForgeTicket(stack.getAmount()));
            } else if (stripVanillaGear && !isForgedItem(stack) && !stack.getEnchantments().isEmpty()) {
                loot.set(i, stripEnchants(stack));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityPickupItem(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        Item itemEnt = event.getItem();
        ItemStack stack = itemEnt.getItemStack();
        if (stack.getType().isAir()) return;

        if (convertLootBooks && stack.getType() == Material.ENCHANTED_BOOK) {
            itemEnt.setItemStack(createForgeTicket(stack.getAmount()));
            player.sendMessage(Component.text("[대장간] ", NamedTextColor.GOLD, TextDecoration.BOLD)
                    .append(plain("인챈트 책이 ", NamedTextColor.WHITE))
                    .append(plainBold("대장간 각인 뽑기권 " + stack.getAmount() + "장", NamedTextColor.YELLOW))
                    .append(plain("으로 자동 전환되었습니다!", NamedTextColor.GREEN)));
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.55f, 1.35f);
        } else if (stripVanillaGear && !isForgedItem(stack) && !stack.getEnchantments().isEmpty()) {
            itemEnt.setItemStack(stripEnchants(stack));
            player.sendMessage(Component.text("[안내] ", NamedTextColor.YELLOW)
                    .append(plain("바닐라 인챈트가 정화되었습니다. 마을 대장장이 NPC에게서 강화하세요!", NamedTextColor.GRAY)));
        }
    }

    private void notifyVanillaBlocked(Player player) {
        player.sendMessage(Component.text("[금지] ", NamedTextColor.RED, TextDecoration.BOLD)
                .append(plain("바닐라 인챈트는 사용할 수 없습니다! 마을의 ", NamedTextColor.WHITE))
                .append(plainBold("대장장이 NPC", NamedTextColor.GOLD))
                .append(plain("에게 가세요!", NamedTextColor.WHITE)));
        player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1.0f);
    }

    private ItemStack stripEnchants(ItemStack original) {
        ItemStack cleaned = original.clone();
        for (Enchantment e : new ArrayList<>(cleaned.getEnchantments().keySet())) {
            cleaned.removeEnchantment(e);
        }
        return cleaned;
    }

    // =========================================================================
    // 아이템 PDC / 티켓 / 강화 & 각인 동기화
    // =========================================================================

    private ItemStack createForgeTicket(int amount) {
        ItemStack stack = new ItemStack(Material.PAPER, Math.max(1, amount));
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(plainBold("대장간 각인 뽑기권", NamedTextColor.GOLD));
            meta.lore(List.of(
                    plain("대장장이 NPC의 각인 뽑기를", NamedTextColor.GRAY),
                    plain("1회 무료로 사용할 수 있는 티켓입니다!", NamedTextColor.YELLOW),
                    Component.empty(),
                    plain("획득처: 낚시 보물 / 던전 탐험", NamedTextColor.DARK_GRAY)
            ));
            meta.setEnchantmentGlintOverride(true);
            meta.getPersistentDataContainer().set(forgeTicketKey, PersistentDataType.BYTE, (byte) 1);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack createProtectTicket(int amount) {
        ItemStack stack = new ItemStack(Material.AMETHYST_SHARD, Math.max(1, amount));
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(plainBold("강화 하락 방지권", NamedTextColor.LIGHT_PURPLE));
            meta.lore(List.of(
                    plain("+5 ~ +10 강화 시도 시 1장을 소모하여", NamedTextColor.GRAY),
                    plain("실패로 인한 강화 단계 하락을 100% 막습니다!", NamedTextColor.AQUA),
                    Component.empty(),
                    plain("구매가: " + formatMoney(protectTicketPrice) + " (+7 시도부터 무조건 이득!)", NamedTextColor.YELLOW)
            ));
            meta.setEnchantmentGlintOverride(true);
            meta.getPersistentDataContainer().set(protectTicketKey, PersistentDataType.BYTE, (byte) 1);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private boolean isTicket(ItemStack stack, NamespacedKey key) {
        if (stack == null || stack.getType().isAir() || !stack.hasItemMeta()) return false;
        Byte marker = stack.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.BYTE);
        return marker != null && marker == (byte) 1;
    }

    private int countTickets(Player player, NamespacedKey key) {
        int total = 0;
        for (ItemStack slot : player.getInventory().getStorageContents()) {
            if (isTicket(slot, key)) total += slot.getAmount();
        }
        return total;
    }

    private boolean consumeTicket(Player player, NamespacedKey key, int amount) {
        if (countTickets(player, key) < amount) return false;
        ItemStack[] storage = player.getInventory().getStorageContents();
        int remain = amount;
        for (int i = 0; i < storage.length && remain > 0; i++) {
            ItemStack slot = storage[i];
            if (isTicket(slot, key)) {
                int take = Math.min(remain, slot.getAmount());
                if (take >= slot.getAmount()) storage[i] = null;
                else slot.setAmount(slot.getAmount() - take);
                remain -= take;
            }
        }
        player.getInventory().setStorageContents(storage);
        return remain == 0;
    }

    private EquipCategory getEquipCategory(ItemStack item) {
        if (item == null || item.getType().isAir()) return null;
        String name = item.getType().name();
        if (item.getType() == Material.FISHING_ROD) return EquipCategory.ROD;
        if (name.endsWith("_PICKAXE") || name.endsWith("_AXE") || name.endsWith("_SHOVEL") || name.endsWith("_HOE")) {
            return EquipCategory.TOOL;
        }
        if (name.endsWith("_SWORD") || item.getType() == Material.BOW || item.getType() == Material.CROSSBOW
                || item.getType() == Material.TRIDENT || item.getType() == Material.MACE) {
            return EquipCategory.WEAPON;
        }
        if (name.endsWith("_HELMET") || name.endsWith("_CHESTPLATE") || name.endsWith("_LEGGINGS") || name.endsWith("_BOOTS")) {
            return EquipCategory.ARMOR;
        }
        return null;
    }

    private boolean isForgedItem(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) return false;
        PersistentDataContainer pdc = item.getItemMeta().getPersistentDataContainer();
        Byte m = pdc.get(forgeManagedKey, PersistentDataType.BYTE);
        if (m != null && m == (byte) 1) return true;
        return getEnhanceLevel(item) > 0 || getImprint(item, 1) != null || getImprint(item, 2) != null;
    }

    private int getEnhanceLevel(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return 0;
        Integer lvl = item.getItemMeta().getPersistentDataContainer().get(enhanceLevelKey, PersistentDataType.INTEGER);
        return lvl != null ? Math.max(0, Math.min(10, lvl)) : 0;
    }

    private Imprint getImprint(ItemStack item, int slot) {
        if (item == null || !item.hasItemMeta()) return null;
        NamespacedKey key = (slot == 2) ? imprint2Key : imprint1Key;
        return Imprint.fromName(item.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING));
    }

    private boolean isSlot2Unlocked(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        if (getEnhanceLevel(item) >= 4) return true;
        Byte b = item.getItemMeta().getPersistentDataContainer().get(slot2UnlockedKey, PersistentDataType.BYTE);
        return b != null && b == (byte) 1;
    }

    private boolean hasImprint(ItemStack item, Imprint target) {
        return getImprint(item, 1) == target || getImprint(item, 2) == target;
    }

    private String ensureForgeUid(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return "";
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        String uid = pdc.get(forgeUidKey, PersistentDataType.STRING);
        if (uid == null || uid.isBlank()) {
            uid = UUID.randomUUID().toString();
            pdc.set(forgeUidKey, PersistentDataType.STRING, uid);
            item.setItemMeta(meta);
        }
        return uid;
    }

    private void applyEnhancementsToItem(ItemStack item, int level, Imprint imp1, Imprint imp2, boolean slot2Unlocked) {
        EquipCategory cat = getEquipCategory(item);
        if (cat == null) return;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;

        int safeLvl = Math.max(0, Math.min(10, level));
        boolean unlocked2 = slot2Unlocked || safeLvl >= 4;

        // 기존 바닐라 인챈트 모두 정리 후 확정 수치로 재동기화
        for (Enchantment e : new ArrayList<>(meta.getEnchants().keySet())) {
            meta.removeEnchant(e);
        }

        Material mat = item.getType();
        if (safeLvl > 0) {
            int unbreak = (safeLvl >= 6) ? 3 : (safeLvl >= 3 ? 2 : 1);
            meta.addEnchant(Enchantment.UNBREAKING, unbreak, true);
            if (safeLvl >= 7) {
                meta.addEnchant(Enchantment.MENDING, 1, true);
            }

            switch (cat) {
                case TOOL -> {
                    int eff = switch (safeLvl) {
                        case 1 -> 1;
                        case 2 -> 2;
                        case 3 -> 3;
                        case 4 -> 4;
                        case 5, 6 -> 5;
                        case 7 -> 6;
                        case 8 -> 7;
                        case 9 -> 8;
                        default -> 10;
                    };
                    meta.addEnchant(Enchantment.EFFICIENCY, eff, true);
                }
                case WEAPON -> {
                    if (mat == Material.BOW) {
                        int pwr = switch (safeLvl) {
                            case 1 -> 1;
                            case 2 -> 2;
                            case 3 -> 3;
                            case 4 -> 4;
                            case 5, 6 -> 5;
                            case 7 -> 6;
                            case 8 -> 7;
                            case 9 -> 8;
                            default -> 10;
                        };
                        meta.addEnchant(Enchantment.POWER, pwr, true);
                        if (safeLvl >= 4) meta.addEnchant(Enchantment.INFINITY, 1, true);
                    } else if (mat == Material.CROSSBOW) {
                        meta.addEnchant(Enchantment.PIERCING, Math.min(4, safeLvl), true);
                        if (safeLvl >= 4) meta.addEnchant(Enchantment.QUICK_CHARGE, safeLvl >= 8 ? 3 : 2, true);
                    } else {
                        int sharp = switch (safeLvl) {
                            case 1 -> 1;
                            case 2 -> 2;
                            case 3 -> 3;
                            case 4 -> 4;
                            case 5, 6 -> 5;
                            case 7 -> 6;
                            case 8 -> 7;
                            case 9 -> 8;
                            default -> 10;
                        };
                        meta.addEnchant(Enchantment.SHARPNESS, sharp, true);
                        if (safeLvl >= 4 && mat.name().endsWith("_SWORD")) {
                            meta.addEnchant(Enchantment.SWEEPING_EDGE, 2, true);
                        }
                    }
                }
                case ARMOR -> {
                    int prot = switch (safeLvl) {
                        case 1 -> 1;
                        case 2 -> 2;
                        case 3 -> 3;
                        case 4, 5, 6 -> 4;
                        case 7 -> 5;
                        case 8 -> 6;
                        case 9 -> 7;
                        default -> 8;
                    };
                    meta.addEnchant(Enchantment.PROTECTION, prot, true);
                }
                case ROD -> {
                    int lure = Math.min(5, safeLvl);
                    meta.addEnchant(Enchantment.LURE, lure, true);
                }
            }
        }

        // 각인 인챈트 반영 (섬세한 손길 vs 행운은 섬손 우선 표시)
        boolean hasSilk = (imp1 == Imprint.TOOL_SILK || imp2 == Imprint.TOOL_SILK);
        applyImprintEnchant(meta, imp1, mat, hasSilk);
        applyImprintEnchant(meta, imp2, mat, hasSilk);

        // PDC 저장
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(forgeManagedKey, PersistentDataType.BYTE, (byte) 1);
        pdc.set(enhanceLevelKey, PersistentDataType.INTEGER, safeLvl);
        if (imp1 != null) pdc.set(imprint1Key, PersistentDataType.STRING, imp1.name());
        else pdc.remove(imprint1Key);
        if (imp2 != null) pdc.set(imprint2Key, PersistentDataType.STRING, imp2.name());
        else pdc.remove(imprint2Key);
        if (unlocked2) pdc.set(slot2UnlockedKey, PersistentDataType.BYTE, (byte) 1);
        else pdc.remove(slot2UnlockedKey);

        // MegaFish 연동 낚싯대 수치 계산
        if (cat == EquipCategory.ROD) {
            double bigBonus = switch (safeLvl) {
                case 5 -> 0.02;
                case 6 -> 0.04;
                case 7 -> 0.05;
                case 8 -> 0.06;
                case 9 -> 0.08;
                case 10 -> 0.10;
                default -> 0.0;
            };
            double rareBonus = 0.0;
            double legMult = 1.0;
            double twinChance = (safeLvl >= 10) ? 0.15 : 0.0;

            for (Imprint imp : new Imprint[]{imp1, imp2}) {
                if (imp == null) continue;
                switch (imp) {
                    case ROD_ANTI_JUNK -> rareBonus += 0.01;
                    case ROD_LUCK_1 -> rareBonus += 0.02;
                    case ROD_LUCK_2 -> bigBonus += 0.05;
                    case ROD_BIG_SENSE -> {
                        bigBonus += 0.05;
                        rareBonus += 0.03;
                    }
                    case ROD_LUCK_3 -> rareBonus += 0.05;
                    case ROD_LEGEND_2X -> legMult = 2.0;
                    default -> {
                    }
                }
            }
            pdc.set(rodBigBonusKey, PersistentDataType.DOUBLE, bigBonus);
            pdc.set(rodRareBonusKey, PersistentDataType.DOUBLE, rareBonus);
            pdc.set(rodLegendaryMultKey, PersistentDataType.DOUBLE, legMult);
            pdc.set(rodTwinChanceKey, PersistentDataType.DOUBLE, twinChance);
        }

        // 반짝임 및 깔끔한 한글 로어
        meta.setEnchantmentGlintOverride(safeLvl > 0 || imp1 != null || imp2 != null);

        List<Component> lore = new ArrayList<>();
        lore.add(plain("━━━ 대장간 장비 정보 ━━━", NamedTextColor.DARK_GRAY));
        NamedTextColor lvlColor = safeLvl >= 10 ? NamedTextColor.GOLD
                : (safeLvl >= 6 ? NamedTextColor.LIGHT_PURPLE : (safeLvl >= 4 ? NamedTextColor.AQUA : NamedTextColor.GREEN));
        lore.add(plain("강화 단계: ", NamedTextColor.GRAY).append(plainBold("+" + safeLvl, lvlColor)));

        String traitSummary = describeLevelTraits(cat, mat, safeLvl);
        if (!traitSummary.isEmpty()) {
            lore.add(plain("강화 효과: ", NamedTextColor.GRAY).append(plain(traitSummary, NamedTextColor.YELLOW)));
        }

        lore.add(Component.empty());
        lore.add(formatImprintLine(1, imp1, true));
        lore.add(formatImprintLine(2, imp2, unlocked2));
        if (hasSilk && (imp1 == Imprint.TOOL_FORTUNE_1 || imp1 == Imprint.TOOL_FORTUNE_2 || imp1 == Imprint.TOOL_FORTUNE_3
                || imp2 == Imprint.TOOL_FORTUNE_1 || imp2 == Imprint.TOOL_FORTUNE_2 || imp2 == Imprint.TOOL_FORTUNE_3)) {
            lore.add(plain("※ 섬세한 손길과 행운 중복 시 섬손이 우선 적용됩니다.", NamedTextColor.DARK_GRAY));
        }
        meta.lore(lore);
        item.setItemMeta(meta);
    }

    private void applyImprintEnchant(ItemMeta meta, Imprint imp, Material mat, boolean hasSilk) {
        if (imp == null) return;
        switch (imp) {
            case TOOL_FORTUNE_1 -> {
                if (!hasSilk) meta.addEnchant(Enchantment.FORTUNE, 1, true);
            }
            case TOOL_FORTUNE_2 -> {
                if (!hasSilk) meta.addEnchant(Enchantment.FORTUNE, 2, true);
            }
            case TOOL_FORTUNE_3 -> {
                if (!hasSilk) meta.addEnchant(Enchantment.FORTUNE, 3, true);
            }
            case TOOL_SILK -> meta.addEnchant(Enchantment.SILK_TOUCH, 1, true);
            case WEP_KNOCKBACK -> meta.addEnchant(mat == Material.BOW ? Enchantment.PUNCH : Enchantment.KNOCKBACK, 1, true);
            case WEP_FIRE -> meta.addEnchant(mat == Material.BOW ? Enchantment.FLAME : Enchantment.FIRE_ASPECT, 1, true);
            case WEP_LOOTING_1 -> meta.addEnchant(Enchantment.LOOTING, 1, true);
            case WEP_LOOTING_2 -> meta.addEnchant(Enchantment.LOOTING, 2, true);
            case WEP_LOOTING_3 -> meta.addEnchant(Enchantment.LOOTING, 3, true);
            case ARM_THORNS -> meta.addEnchant(Enchantment.THORNS, 1, true);
            case ARM_BLAST -> meta.addEnchant(Enchantment.BLAST_PROTECTION, 1, true);
            case ARM_FEATHER_1 -> meta.addEnchant(Enchantment.FEATHER_FALLING, 1, true);
            case ARM_FEATHER_2 -> meta.addEnchant(Enchantment.FEATHER_FALLING, 2, true);
            case ARM_FEATHER_3 -> meta.addEnchant(Enchantment.FEATHER_FALLING, 3, true);
            case ARM_FEATHER_4 -> meta.addEnchant(Enchantment.FEATHER_FALLING, 4, true);
            case ARM_RESP_1 -> meta.addEnchant(Enchantment.RESPIRATION, 1, true);
            case ARM_RESP_2 -> meta.addEnchant(Enchantment.RESPIRATION, 2, true);
            case ARM_RESP_3 -> meta.addEnchant(Enchantment.RESPIRATION, 3, true);
            case ARM_AQUA -> meta.addEnchant(Enchantment.AQUA_AFFINITY, 1, true);
            case ARM_DEPTH -> meta.addEnchant(Enchantment.DEPTH_STRIDER, 2, true);
            case ROD_LUCK_1 -> meta.addEnchant(Enchantment.LUCK_OF_THE_SEA, 1, true);
            case ROD_LUCK_2 -> meta.addEnchant(Enchantment.LUCK_OF_THE_SEA, 2, true);
            case ROD_LUCK_3 -> meta.addEnchant(Enchantment.LUCK_OF_THE_SEA, 3, true);
            default -> {
            }
        }
    }

    private Component formatImprintLine(int slot, Imprint imp, boolean unlocked) {
        if (!unlocked) {
            return plain("각인 " + slot + ": ", NamedTextColor.GRAY)
                    .append(plain("잠김 (+4 또는 " + formatMoney(slot2UnlockPrice) + ")", NamedTextColor.DARK_GRAY));
        }
        if (imp == null) {
            return plain("각인 " + slot + ": ", NamedTextColor.GRAY).append(plain("비어 있음", NamedTextColor.DARK_GRAY));
        }
        return plain("각인 " + slot + ": ", NamedTextColor.GRAY)
                .append(plainBold("[" + imp.rarity.label + "] " + imp.label, imp.rarity.color))
                .append(plain(" (" + imp.desc + ")", NamedTextColor.WHITE));
    }

    private String describeLevelTraits(EquipCategory cat, Material mat, int lvl) {
        if (lvl <= 0) return "";
        return switch (cat) {
            case TOOL -> {
                if (lvl >= 10) yield (mat.name().endsWith("_AXE") ? "32칸 일괄 벌목" : "3×3 채광") + " · 자동제련 · 자석 · 수선";
                if (lvl >= 7) yield (mat.name().endsWith("_AXE") ? "16칸 벌목" : "2×2 채광") + " · 자동제련 · 자석 · 수선";
                if (lvl >= 6) yield (mat.name().endsWith("_AXE") ? "16칸 벌목" : "2×2 채광") + " · 자동제련 · 자석";
                if (lvl >= 5) yield "자동제련 · 자석 손길";
                if (lvl >= 4) yield "자석 손길 (Shift시 기본 채광)";
                yield "기본 효율·내구성 증가";
            }
            case WEAPON -> {
                if (lvl >= 10) yield "전설 일격(20% 1.6배) · 흡혈 · 치명타+15% · 수선";
                if (lvl >= 7) yield "흡혈(12%) · 치명타+15% · 수선";
                if (lvl >= 6) yield "흡혈(12%) · 치명타+15%";
                if (lvl >= 5) yield "치명타 피해+15%";
                if (lvl >= 4) yield (mat == Material.BOW ? "무한 화살" : "범위 베기");
                yield "기본 공격력·내구성 증가";
            }
            case ARMOR -> {
                if (lvl >= 10) yield "이속+10% · 체력+1칸 · 낙하감쇠 · 수선";
                if (lvl >= 7) yield "이속+5% · 체력+1칸 · 낙하감쇠 · 수선";
                if (lvl >= 6) yield "이속+5% · 체력+1칸(풀셋) · 낙하감쇠";
                if (lvl >= 5) yield "이속+5%(풀셋) · 낙하감쇠";
                if (lvl >= 4) yield "낙하 감쇠 기초";
                yield "기본 보호·내구성 증가";
            }
            case ROD -> {
                if (lvl >= 10) yield "쌍낚시 15% · 대물+10% · 수선";
                if (lvl >= 8) yield "대물+" + (lvl == 8 ? 6 : 8) + "% · 수선";
                if (lvl >= 7) yield "대물+5% · 수선";
                if (lvl >= 6) yield "대물+4% · 입질 가속";
                if (lvl >= 5) yield "대물+2% · 입질 가속";
                if (lvl >= 4) yield "입질 가속";
                yield "기본 미끼·내구성 증가";
            }
        };
    }

    // =========================================================================
    // 실전 효과: 채광(자석·자동제련·2×2/3×3·일괄벌목·광맥탐지)
    // =========================================================================

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        if (activeAreaMiners.contains(uuid)) return;

        ItemStack tool = player.getInventory().getItemInMainHand();
        if (getEquipCategory(tool) != EquipCategory.TOOL || !isForgedItem(tool)) return;

        int level = getEnhanceLevel(tool);
        boolean hasMagnet = level >= 4;
        boolean hasSmelt = level >= 5;
        boolean hasExp = hasImprint(tool, Imprint.TOOL_EXP);
        boolean hasDoubleOre = hasImprint(tool, Imprint.TOOL_DOUBLE_ORE);
        boolean hasOreSense = hasImprint(tool, Imprint.TOOL_ORE_SENSE);

        Block origin = event.getBlock();
        Material originType = origin.getType();

        if (hasExp && ThreadLocalRandom.current().nextDouble() < 0.40) {
            event.setExpToDrop(event.getExpToDrop() + 2);
        }

        if (hasOreSense && isOreBlock(originType)) {
            int nearby = countNearbyOres(origin, 3);
            if (nearby > 0) {
                player.sendActionBar(plain("[광맥 탐지] 주변에 숨은 광석이 " + nearby + "개 있습니다!", NamedTextColor.AQUA));
            }
            player.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 80, 0, true, false, true));
        }

        if (hasMagnet || hasSmelt || hasDoubleOre) {
            event.setDropItems(false);
            deliverProcessedDrops(player, origin, tool, hasSmelt, hasMagnet, hasDoubleOre);
        }

        if (level >= 8) {
            origin.getWorld().spawnParticle(
                    level >= 10 ? Particle.END_ROD : Particle.FLAME,
                    origin.getLocation().add(0.5, 0.5, 0.5),
                    level >= 10 ? 8 : 5, 0.25, 0.25, 0.25, 0.03
            );
        }

        // 범위 채광 (2×2 / 3×3) 및 일괄 벌목 (Shift 웅크리기 시 단일 채광)
        if (level >= 6 && !player.isSneaking()) {
            String tName = tool.getType().name();
            List<Block> targets;
            if (tName.endsWith("_AXE") && isLogBlock(originType)) {
                targets = collectConnectedLogs(origin, level >= 10 ? 32 : 16);
            } else if ((tName.endsWith("_PICKAXE") || tName.endsWith("_SHOVEL")) && originType.isSolid()) {
                BlockFace face = playerLastFace.getOrDefault(uuid, BlockFace.NORTH);
                targets = collectAreaBlocks(origin, face, level >= 10 ? 3 : 2, tool);
            } else {
                targets = List.of();
            }

            if (!targets.isEmpty()) {
                activeAreaMiners.add(uuid);
                try {
                    for (Block b : targets) {
                        if (tool.getType().isAir()) break;
                        BlockBreakEvent sub = new BlockBreakEvent(b, player);
                        Bukkit.getPluginManager().callEvent(sub);
                        if (sub.isCancelled()) continue;

                        if (sub.isDropItems()) {
                            deliverProcessedDrops(player, b, tool, hasSmelt, hasMagnet, hasDoubleOre);
                        }
                        b.setType(Material.AIR);
                        applyExtraToolDamage(player, tool);
                    }
                } finally {
                    activeAreaMiners.remove(uuid);
                }
            }
        }
    }

    private void deliverProcessedDrops(Player player, Block block, ItemStack tool,
                                       boolean smelt, boolean magnet, boolean doubleOre) {
        CollectionDrops:
        {
            List<ItemStack> drops = new ArrayList<>(block.getDrops(tool, player));
            if (drops.isEmpty()) break CollectionDrops;

            boolean doubled = doubleOre && isOreBlock(block.getType())
                    && ThreadLocalRandom.current().nextDouble() < 0.10;
            if (doubled) {
                player.sendActionBar(plainBold("[황금 곡괭이!] 광석 드롭 2배!", NamedTextColor.GOLD));
            }

            for (ItemStack raw : drops) {
                ItemStack out = raw.clone();
                if (smelt) {
                    Material smelted = smeltMap.get(out.getType());
                    if (smelted != null) {
                        out.setType(smelted);
                    }
                }
                if (doubled) {
                    out.setAmount(Math.min(out.getMaxStackSize(), out.getAmount() * 2));
                }
                if (magnet) {
                    Map<Integer, ItemStack> left = player.getInventory().addItem(out);
                    for (ItemStack drop : left.values()) {
                        player.getWorld().dropItemNaturally(player.getLocation(), drop);
                    }
                } else {
                    block.getWorld().dropItemNaturally(block.getLocation().add(0.5, 0.5, 0.5), out);
                }
            }
        }
    }

    private List<Block> collectAreaBlocks(Block origin, BlockFace face, int size, ItemStack tool) {
        List<Block> result = new ArrayList<>();
        float baseHardness = origin.getType().getHardness();
        if (baseHardness < 0) return result;

        int min = (size == 3) ? -1 : 0;
        int max = 1;

        for (int a = min; a <= max; a++) {
            for (int b = min; b <= max; b++) {
                if (a == 0 && b == 0) continue;
                Block target = switch (face) {
                    case UP, DOWN -> origin.getRelative(a, 0, b);
                    case EAST, WEST -> origin.getRelative(0, b, a);
                    default -> origin.getRelative(a, b, 0);
                };
                if (!canAreaBreak(target, baseHardness, tool)) continue;
                result.add(target);
            }
        }
        return result;
    }

    private boolean canAreaBreak(Block target, float baseHardness, ItemStack tool) {
        Material m = target.getType();
        if (m.isAir() || target.isLiquid() || !m.isSolid()) return false;
        if (m == Material.BEDROCK || m == Material.BARRIER || m == Material.END_PORTAL_FRAME
                || m == Material.SPAWNER || m == Material.REINFORCED_DEEPSLATE) return false;
        if (target.getState() instanceof Container) return false;
        float h = m.getHardness();
        if (h < 0 || h > baseHardness + 3.0f) return false;
        return target.isPreferredTool(tool);
    }

    private List<Block> collectConnectedLogs(Block origin, int limit) {
        Material logType = origin.getType();
        List<Block> found = new ArrayList<>();
        Set<Block> visited = new HashSet<>();
        Deque<Block> queue = new ArrayDeque<>();
        queue.add(origin);
        visited.add(origin);

        while (!queue.isEmpty() && found.size() < limit) {
            Block cur = queue.poll();
            if (!cur.equals(origin)) {
                found.add(cur);
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = 0; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        Block next = cur.getRelative(dx, dy, dz);
                        if (visited.add(next) && next.getType() == logType) {
                            queue.add(next);
                        }
                    }
                }
            }
        }
        return found;
    }

    private void applyExtraToolDamage(Player player, ItemStack tool) {
        ItemMeta meta = tool.getItemMeta();
        if (!(meta instanceof Damageable dmg)) return;
        if (hasImprint(tool, Imprint.TOOL_TOUGH) && ThreadLocalRandom.current().nextDouble() < 0.25) return;
        int unb = tool.getEnchantmentLevel(Enchantment.UNBREAKING);
        if (unb > 0 && ThreadLocalRandom.current().nextDouble() >= (1.0 / (unb + 1.0))) return;

        int maxDur = tool.getType().getMaxDurability();
        if (maxDur <= 0) return;
        int next = dmg.getDamage() + 1;
        if (next >= maxDur - 1) {
            // 실수로 파괴되지 않도록 내구도 1 남기기 보호
            dmg.setDamage(maxDur - 1);
            tool.setItemMeta(meta);
            return;
        }
        dmg.setDamage(next);
        tool.setItemMeta(meta);
    }

    @EventHandler(ignoreCancelled = true)
    public void onItemDamage(PlayerItemDamageEvent event) {
        if (hasImprint(event.getItem(), Imprint.TOOL_TOUGH) && ThreadLocalRandom.current().nextDouble() < 0.25) {
            event.setCancelled(true);
        }
    }

    private boolean isOreBlock(Material m) {
        return m.name().endsWith("_ORE") || m == Material.ANCIENT_DEBRIS || m == Material.GILDED_BLACKSTONE;
    }

    private boolean isLogBlock(Material m) {
        String n = m.name();
        return n.endsWith("_LOG") || n.endsWith("_WOOD") || n.endsWith("_STEM");
    }

    private int countNearbyOres(Block origin, int radius) {
        int count = 0;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) continue;
                    Material m = origin.getRelative(dx, dy, dz).getType();
                    if (m == Material.DIAMOND_ORE || m == Material.DEEPSLATE_DIAMOND_ORE
                            || m == Material.GOLD_ORE || m == Material.DEEPSLATE_GOLD_ORE
                            || m == Material.IRON_ORE || m == Material.DEEPSLATE_IRON_ORE
                            || m == Material.EMERALD_ORE || m == Material.DEEPSLATE_EMERALD_ORE
                            || m == Material.ANCIENT_DEBRIS) {
                        count++;
                    }
                }
            }
        }
        return count;
    }

    // =========================================================================
    // 실전 효과: 무기(치명타·흡혈·전설 일격·언데드 강타·관통·약탈) & 방어구(낙하·불굴·이속·체력)
    // =========================================================================

    @EventHandler(ignoreCancelled = true)
    public void onShootBow(EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player)) return;
        ItemStack bow = event.getBow();
        if (!isForgedItem(bow)) return;
        PersistentDataContainer pdc = event.getProjectile().getPersistentDataContainer();
        pdc.set(arrowLevelKey, PersistentDataType.INTEGER, getEnhanceLevel(bow));
        Imprint i1 = getImprint(bow, 1);
        Imprint i2 = getImprint(bow, 2);
        if (i1 != null) pdc.set(arrowImprint1Key, PersistentDataType.STRING, i1.name());
        if (i2 != null) pdc.set(arrowImprint2Key, PersistentDataType.STRING, i2.name());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof LivingEntity victim)) return;

        Player attacker = null;
        int level = 0;
        Imprint imp1 = null;
        Imprint imp2 = null;
        boolean ranged = false;

        if (event.getDamager() instanceof Player p) {
            attacker = p;
            ItemStack wep = p.getInventory().getItemInMainHand();
            if (getEquipCategory(wep) == EquipCategory.WEAPON && isForgedItem(wep)) {
                level = getEnhanceLevel(wep);
                imp1 = getImprint(wep, 1);
                imp2 = getImprint(wep, 2);
            }
        } else if (event.getDamager() instanceof Projectile proj && proj.getShooter() instanceof Player p) {
            attacker = p;
            ranged = true;
            PersistentDataContainer pdc = proj.getPersistentDataContainer();
            Integer lvl = pdc.get(arrowLevelKey, PersistentDataType.INTEGER);
            if (lvl != null) level = lvl;
            imp1 = Imprint.fromName(pdc.get(arrowImprint1Key, PersistentDataType.STRING));
            imp2 = Imprint.fromName(pdc.get(arrowImprint2Key, PersistentDataType.STRING));
        }

        if (attacker == null || (level == 0 && imp1 == null && imp2 == null)) return;

        double damage = event.getDamage();
        boolean smite = (imp1 == Imprint.WEP_SMITE || imp2 == Imprint.WEP_SMITE);
        boolean pierce = (imp1 == Imprint.WEP_PIERCE || imp2 == Imprint.WEP_PIERCE);

        if (smite && isUndead(victim.getType())) {
            damage *= 1.20;
        }
        if (pierce) {
            damage += 2.0;
        }
        if (level >= 5 && (ranged || (attacker.getFallDistance() > 0 && !attacker.isOnGround() && !attacker.isInWater()))) {
            damage *= 1.15;
        }
        if (level >= 10 && ThreadLocalRandom.current().nextDouble() < 0.20) {
            damage *= 1.60;
            victim.getWorld().spawnParticle(Particle.ENCHANTED_HIT, victim.getLocation().add(0, 1.0, 0), 18, 0.4, 0.5, 0.4, 0.1);
            victim.getWorld().playSound(victim.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.35f, 1.5f);
            attacker.sendActionBar(plainBold("[전설 일격!] 1.6배 폭발 피해!", NamedTextColor.GOLD));
        }
        event.setDamage(damage);

        if (level >= 6) {
            double heal = Math.min(4.0, damage * 0.12);
            AttributeInstance maxHpAttr = attacker.getAttribute(Attribute.MAX_HEALTH);
            double maxHp = (maxHpAttr != null) ? maxHpAttr.getValue() : 20.0;
            attacker.setHealth(Math.min(maxHp, attacker.getHealth() + heal));
        }
        if (level >= 8) {
            victim.getWorld().spawnParticle(Particle.CRIT, victim.getLocation().add(0, 1.0, 0), 8, 0.3, 0.3, 0.3, 0.08);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;

        // 낙하 감쇠 (+4 이상 방어구 / 부츠 외 가벼운 착지 각인)
        if (event.getCause() == EntityDamageEvent.DamageCause.FALL) {
            double reduction = 0.0;
            ItemStack[] armor = player.getInventory().getArmorContents();
            for (ItemStack piece : armor) {
                if (!isForgedItem(piece)) continue;
                if (getEnhanceLevel(piece) >= 4) reduction += 0.08;
                if (!piece.getType().name().endsWith("_BOOTS")) {
                    for (int s = 1; s <= 2; s++) {
                        Imprint imp = getImprint(piece, s);
                        if (imp == Imprint.ARM_FEATHER_1) reduction += 0.10;
                        else if (imp == Imprint.ARM_FEATHER_2) reduction += 0.18;
                        else if (imp == Imprint.ARM_FEATHER_3) reduction += 0.25;
                        else if (imp == Imprint.ARM_FEATHER_4) reduction += 0.35;
                    }
                }
            }
            if (reduction > 0.0) {
                event.setDamage(event.getDamage() * Math.max(0.20, 1.0 - Math.min(0.80, reduction)));
            }
        }

        // 치명상 생존 (전설 각인: 불굴의 생존, 쿨타임 5분)
        if (event.getFinalDamage() >= player.getHealth()) {
            boolean hasSecondChance = false;
            for (ItemStack piece : player.getInventory().getArmorContents()) {
                if (hasImprint(piece, Imprint.ARM_SECOND_CHANCE)) {
                    hasSecondChance = true;
                    break;
                }
            }
            if (hasSecondChance) {
                long now = System.currentTimeMillis();
                long readyAt = secondChanceCooldowns.getOrDefault(player.getUniqueId(), 0L);
                if (now >= readyAt) {
                    secondChanceCooldowns.put(player.getUniqueId(), now + SECOND_CHANCE_COOLDOWN_MS);
                    event.setCancelled(true);
                    AttributeInstance maxHpAttr = player.getAttribute(Attribute.MAX_HEALTH);
                    double maxHp = (maxHpAttr != null) ? maxHpAttr.getValue() : 20.0;
                    player.setHealth(Math.min(maxHp, 4.0));
                    player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 80, 1));
                    player.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, player.getLocation().add(0, 1, 0), 25, 0.5, 0.7, 0.5, 0.2);
                    player.playSound(player.getLocation(), Sound.ENTITY_TOTEM_USE, 0.8f, 1.2f);
                    player.sendMessage(Component.text("[불굴의 생존!] ", NamedTextColor.GOLD, TextDecoration.BOLD)
                            .append(plain("전설 각인이 치명상을 막아냈습니다! (재사용 대기: 5분)", NamedTextColor.YELLOW)));
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityDeath(EntityDeathEvent event) {
        if (event.getEntity() instanceof Player) return;

        List<ItemStack> drops = event.getDrops();
        for (int i = 0; i < drops.size(); i++) {
            ItemStack d = drops.get(i);
            if (d == null || d.getType().isAir()) continue;
            if (convertLootBooks && d.getType() == Material.ENCHANTED_BOOK) {
                drops.set(i, createForgeTicket(d.getAmount()));
            } else if (stripVanillaGear && !isForgedItem(d) && !d.getEnchantments().isEmpty()) {
                drops.set(i, stripEnchants(d));
            }
        }

        Player killer = event.getEntity().getKiller();
        if (killer == null) return;
        ItemStack wep = killer.getInventory().getItemInMainHand();
        if (isForgedItem(wep) && hasImprint(wep, Imprint.WEP_DOUBLE_LOOT)
                && ThreadLocalRandom.current().nextDouble() < 0.15) {
            List<ItemStack> extras = new ArrayList<>();
            for (ItemStack d : drops) {
                if (d == null || d.getType().isAir() || isTicket(d, forgeTicketKey)) continue;
                extras.add(d.clone());
            }
            drops.addAll(extras);
            killer.sendActionBar(plainBold("[풍요의 사냥!] 전리품 드롭 2배!", NamedTextColor.GOLD));
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPlayerFish(PlayerFishEvent event) {
        Player player = event.getPlayer();
        ItemStack rod = player.getInventory().getItemInMainHand();
        if (rod.getType() != Material.FISHING_ROD) rod = player.getInventory().getItemInOffHand();
        if (rod.getType() != Material.FISHING_ROD || !isForgedItem(rod)) return;

        if (event.getState() == PlayerFishEvent.State.BITE && hasImprint(rod, Imprint.ROD_ALERT)) {
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.7f);
            player.sendActionBar(plainBold("[입질 감지!] 지금 당기세요!", NamedTextColor.AQUA));
            return;
        }
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH) return;

        if (hasImprint(rod, Imprint.ROD_EXP)) {
            event.setExpToDrop(event.getExpToDrop() + 4);
        }
        if (hasImprint(rod, Imprint.ROD_ANTI_JUNK) && event.getCaught() instanceof Item caughtItem) {
            Material type = caughtItem.getItemStack().getType();
            if (isJunkLoot(type) && ThreadLocalRandom.current().nextDouble() < 0.35) {
                Material fish = ThreadLocalRandom.current().nextBoolean() ? Material.COD : Material.SALMON;
                caughtItem.setItemStack(new ItemStack(fish));
            }
        }
    }

    private boolean isJunkLoot(Material m) {
        return m == Material.BOWL || m == Material.LEATHER_BOOTS || m == Material.STICK
                || m == Material.STRING || m == Material.BONE || m == Material.ROTTEN_FLESH
                || m == Material.TRIPWIRE_HOOK || m == Material.INK_SAC || m == Material.LILY_PAD;
    }

    private boolean isUndead(EntityType type) {
        return switch (type) {
            case ZOMBIE, HUSK, DROWNED, ZOMBIE_VILLAGER, ZOMBIFIED_PIGLIN, ZOGLIN,
                 SKELETON, STRAY, WITHER_SKELETON, BOGGED, PHANTOM, WITHER -> true;
            default -> false;
        };
    }

    // 방어구 이속/체력 보너스: 아이템 기본 방어력을 절대 건드리지 않도록 플레이어 transient 모디파이어로 동기화!
    private void syncAllPlayersArmorModifiers() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            syncPlayerArmorModifiers(player);
        }
    }

    private void syncPlayerArmorModifiers(Player player) {
        double speedBonus = 0.0;
        double hpBonus = 0.0;
        for (ItemStack piece : player.getInventory().getArmorContents()) {
            if (!isForgedItem(piece)) continue;
            int lvl = getEnhanceLevel(piece);
            if (lvl >= 10) speedBonus += 0.025;
            else if (lvl >= 5) speedBonus += 0.0125;
            if (lvl >= 6) hpBonus += 0.5;
        }
        // 풀세트 4부위 착용 시 +5% / +10% 이속, 최대 체력 +2.0 HP(+1칸)
        updateTransientModifier(player.getAttribute(Attribute.MOVEMENT_SPEED), modSpeedKey,
                speedBonus, AttributeModifier.Operation.MULTIPLY_SCALAR_1);
        updateTransientModifier(player.getAttribute(Attribute.MAX_HEALTH), modHealthKey,
                hpBonus, AttributeModifier.Operation.ADD_NUMBER);
    }

    private void updateTransientModifier(AttributeInstance attr, NamespacedKey key,
                                         double amount, AttributeModifier.Operation op) {
        if (attr == null) return;
        AttributeModifier existing = attr.getModifier(key);
        if (existing != null && Math.abs(existing.getAmount() - amount) < 0.0001) return;
        if (existing != null) attr.removeModifier(key);
        if (amount > 0.0) {
            attr.addTransientModifier(new AttributeModifier(key, amount, op));
        }
    }

    private void clearArmorModifiers(Player player) {
        AttributeInstance sp = player.getAttribute(Attribute.MOVEMENT_SPEED);
        if (sp != null) sp.removeModifier(modSpeedKey);
        AttributeInstance hp = player.getAttribute(Attribute.MAX_HEALTH);
        if (hp != null) {
            hp.removeModifier(modHealthKey);
            if (player.getHealth() > hp.getValue()) {
                player.setHealth(Math.max(1.0, hp.getValue()));
            }
        }
    }

    // =========================================================================
    // 대장장이 NPC 소환 · 제거 · 보호
    // =========================================================================

    private Villager.Profession resolveProfession(String raw) {
        if (raw == null) return Villager.Profession.TOOLSMITH;
        return switch (raw.toUpperCase(Locale.ROOT)) {
            case "ARMORER" -> Villager.Profession.ARMORER;
            case "WEAPONSMITH" -> Villager.Profession.WEAPONSMITH;
            case "MASON" -> Villager.Profession.MASON;
            default -> Villager.Profession.TOOLSMITH;
        };
    }

    private void spawnForgeNpc(Player player) {
        Location loc = player.getLocation();
        World world = loc.getWorld();
        if (world == null) {
            player.sendMessage(errorMsg("현재 월드 정보를 찾을 수 없습니다."));
            return;
        }
        Villager villager = world.spawn(loc, Villager.class, v -> {
            v.setProfession(resolveProfession(npcProfessionName));
            v.setVillagerLevel(5);
            v.setVillagerExperience(1);
            v.setAI(false);
            v.setSilent(true);
            v.setInvulnerable(true);
            v.setCollidable(false);
            v.setPersistent(true);
            v.setRemoveWhenFarAway(false);
            v.getPersistentDataContainer().set(npcTagKey, PersistentDataType.BYTE, (byte) 1);
        });

        Location labelLoc = loc.clone().add(0.0, 2.30, 0.0);
        Component labelText = Component.text(npcDisplayName, NamedTextColor.GOLD, TextDecoration.BOLD)
                .append(Component.newline())
                .append(Component.text(npcSubtitle, NamedTextColor.YELLOW).decoration(TextDecoration.BOLD, false));

        world.spawn(labelLoc, TextDisplay.class, display -> {
            display.text(labelText);
            display.setBillboard(Display.Billboard.CENTER);
            display.setDefaultBackground(false);
            display.setBackgroundColor(Color.fromARGB(135, 38, 16, 16));
            display.setShadowed(true);
            display.setSeeThrough(false);
            display.setInvulnerable(true);
            display.setPersistent(true);
            display.getPersistentDataContainer().set(npcLabelOwnerKey, PersistentDataType.STRING, villager.getUniqueId().toString());
        });

        player.playSound(loc, Sound.BLOCK_ANVIL_USE, 0.7f, 1.0f);
        player.sendMessage(Component.text("[대장간 NPC] ", NamedTextColor.GOLD)
                .append(plain("현재 위치에 대장장이 NPC를 소환했습니다! (제거: NPC를 보고 /대장간npc 제거)", NamedTextColor.GREEN)));
    }

    private void removeLookedForgeNpc(Player player) {
        Location eye = player.getEyeLocation();
        Vector direction = eye.getDirection().normalize();
        Villager best = null;
        double bestScore = -1.0;

        for (Entity e : player.getNearbyEntities(6.0, 6.0, 6.0)) {
            if (!(e instanceof Villager v) || !isForgeNpc(v)) continue;
            Vector to = v.getLocation().add(0, 1, 0).toVector().subtract(eye.toVector());
            double dist = to.length();
            if (dist > 6.5) continue;
            double dot = to.normalize().dot(direction);
            if (dot > 0.78 && (dot - dist * 0.03) > bestScore) {
                bestScore = dot - dist * 0.03;
                best = v;
            }
        }
        if (best == null) {
            player.sendMessage(errorMsg("6칸 이내에서 바라보는 대장장이 NPC를 찾지 못했습니다."));
            return;
        }
        removeNpcLabels(best);
        best.remove();
        player.playSound(player.getLocation(), Sound.ENTITY_ITEM_BREAK, 0.6f, 1.0f);
        player.sendMessage(Component.text("[대장간 NPC] ", NamedTextColor.GOLD)
                .append(plain("대장장이 NPC와 이름표를 제거했습니다.", NamedTextColor.YELLOW)));
    }

    private void removeNpcLabels(Entity villager) {
        String ownerId = villager.getUniqueId().toString();
        for (Entity nearby : villager.getNearbyEntities(3.0, 5.0, 3.0)) {
            if (nearby instanceof TextDisplay display) {
                String tag = display.getPersistentDataContainer().get(npcLabelOwnerKey, PersistentDataType.STRING);
                if (ownerId.equals(tag)) display.remove();
            }
        }
    }

    private boolean isForgeNpc(Entity e) {
        if (e == null) return false;
        Byte m = e.getPersistentDataContainer().get(npcTagKey, PersistentDataType.BYTE);
        return m != null && m == (byte) 1;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerInteractEntity(PlayerInteractEntityEvent event) {
        Entity target = event.getRightClicked();
        if (isForgeNpc(target)) {
            event.setCancelled(true);
            if (event.getHand() != EquipmentSlot.HAND) return;
            Player player = event.getPlayer();
            selectDefaultHeldSlot(player);
            openForgeEntry(player);
            player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_LAND, 0.45f, 1.25f);
            return;
        }
        // 일반 살아 있는 주민(AI=true)의 인챈트 책 거래만 정리 (StockShop/MegaFish NPC는 보호!)
        if (target instanceof Villager villager && villager.hasAI()) {
            sanitizeVillagerTrades(villager);
        }
    }

    @EventHandler
    public void onNpcDamage(EntityDamageEvent e) {
        if (isForgeNpc(e.getEntity())) e.setCancelled(true);
    }

    @EventHandler
    public void onNpcCombust(EntityCombustEvent e) {
        if (isForgeNpc(e.getEntity())) e.setCancelled(true);
    }

    @EventHandler
    public void onNpcTransform(EntityTransformEvent e) {
        if (isForgeNpc(e.getEntity())) e.setCancelled(true);
    }

    @EventHandler
    public void onNpcCareer(VillagerCareerChangeEvent e) {
        if (isForgeNpc(e.getEntity())) e.setCancelled(true);
    }

    // =========================================================================
    // GUI 시스템 (메인 / 강화 / 각인 뽑기 / 결과 선택 / 확률표)
    // =========================================================================

    private void selectDefaultHeldSlot(Player player) {
        int held = player.getInventory().getHeldItemSlot();
        ItemStack stack = player.getInventory().getItem(held);
        if (getEquipCategory(stack) != null) {
            selectedSlots.put(player.getUniqueId(), held);
        }
    }

    private ItemStack getTargetItem(Player player) {
        Integer slot = selectedSlots.get(player.getUniqueId());
        if (slot == null || slot < 0 || slot > 35) return null;
        ItemStack item = player.getInventory().getItem(slot);
        return getEquipCategory(item) != null ? item : null;
    }

    private void openForgeEntry(Player player) {
        if (pendingGachaMap.containsKey(player.getUniqueId())) {
            openGachaConfirmGui(player);
        } else {
            openMainGui(player);
        }
    }

    private void openMainGui(Player player) {
        ForgeGuiHolder holder = new ForgeGuiHolder(GuiType.MAIN);
        Inventory inv = Bukkit.createInventory(holder, 45, plainBold("CustomForge 대장간", NamedTextColor.GOLD));
        holder.setInventory(inv);
        renderMainGui(holder, player);
        player.openInventory(inv);
    }

    private void openEnhanceGui(Player player) {
        if (getTargetItem(player) == null) {
            player.sendMessage(errorMsg("강화할 장비(도구/무기/방어구/낚싯대)를 손에 들거나 인벤토리에서 클릭해 주세요!"));
            return;
        }
        ForgeGuiHolder holder = new ForgeGuiHolder(GuiType.ENHANCE);
        Inventory inv = Bukkit.createInventory(holder, 36, plainBold("장비 강화 (0 ~ +10)", NamedTextColor.AQUA));
        holder.setInventory(inv);
        renderEnhanceGui(holder, player);
        player.openInventory(inv);
    }

    private void openGachaGui(Player player) {
        if (pendingGachaMap.containsKey(player.getUniqueId())) {
            openGachaConfirmGui(player);
            return;
        }
        if (getTargetItem(player) == null) {
            player.sendMessage(errorMsg("각인할 장비(도구/무기/방어구/낚싯대)를 손에 들거나 인벤토리에서 클릭해 주세요!"));
            return;
        }
        ForgeGuiHolder holder = new ForgeGuiHolder(GuiType.GACHA);
        Inventory inv = Bukkit.createInventory(holder, 36, plainBold("대장간 각인 뽑기", NamedTextColor.LIGHT_PURPLE));
        holder.setInventory(inv);
        renderGachaGui(holder, player);
        player.openInventory(inv);
    }

    private void openGachaConfirmGui(Player player) {
        ForgeGuiHolder holder = new ForgeGuiHolder(GuiType.GACHA_CONFIRM);
        Inventory inv = Bukkit.createInventory(holder, 27, plainBold("각인 결과 선택!", NamedTextColor.GOLD));
        holder.setInventory(inv);
        renderGachaConfirmGui(holder, player);
        player.openInventory(inv);
    }

    private void openGuideGui(Player player) {
        ForgeGuiHolder holder = new ForgeGuiHolder(GuiType.GUIDE);
        Inventory inv = Bukkit.createInventory(holder, 27, plainBold("강화 · 각인 확률표", NamedTextColor.DARK_AQUA));
        holder.setInventory(inv);
        renderGuideGui(holder, player);
        player.openInventory(inv);
    }

    private void renderMainGui(ForgeGuiHolder holder, Player player) {
        Inventory inv = holder.getInventory();
        inv.clear();
        fillBackground(inv, Material.GRAY_STAINED_GLASS_PANE);
        inv.setItem(0, simpleIcon(Material.ORANGE_STAINED_GLASS_PANE, Component.text(" "), List.of()));
        inv.setItem(8, simpleIcon(Material.ORANGE_STAINED_GLASS_PANE, Component.text(" "), List.of()));

        ItemStack target = getTargetItem(player);
        inv.setItem(4, buildTargetPreview(target, true));

        // 슬롯 11: 강화
        List<Component> enhLore = new ArrayList<>();
        if (target != null) {
            int cur = getEnhanceLevel(target);
            if (cur >= 10) {
                enhLore.add(plain("이미 최고 단계 (+10)입니다!", NamedTextColor.GOLD));
            } else {
                LevelRule r = levelRules.get(cur + 1);
                enhLore.add(plain("현재: +" + cur + " → 다음: +" + (cur + 1), NamedTextColor.WHITE));
                enhLore.add(plain("비용: " + formatMoney(r.cost), NamedTextColor.YELLOW));
                enhLore.add(plain("성공 " + pct(r.success) + " / 유지 " + pct(r.keep) + " / 하락 " + pct(r.down), NamedTextColor.AQUA));
            }
        } else {
            enhLore.add(plain("먼저 아래 인벤토리에서 장비를 클릭하세요!", NamedTextColor.GRAY));
        }
        enhLore.add(Component.empty());
        enhLore.add(plain("▶ 클릭하여 강화 창 열기", NamedTextColor.GREEN));
        inv.setItem(11, simpleIcon(Material.ANVIL, plainBold("장비 강화 (0 → +10)", NamedTextColor.AQUA), enhLore));

        // 슬롯 13: 각인 뽑기
        int tickets = countTickets(player, forgeTicketKey);
        PityData pity = getPity(player.getUniqueId());
        inv.setItem(13, simpleIcon(
                Material.NETHER_STAR,
                plainBold("대장간 각인 뽑기", NamedTextColor.LIGHT_PURPLE),
                List.of(
                        plain("보유 뽑기권: " + tickets + "장", NamedTextColor.GOLD),
                        plain("비용: 뽑기권 1장 (없으면 " + formatMoney(gachaCostMoney) + " + " + gachaCostLevels + "Lv)", NamedTextColor.WHITE),
                        plain("천장: 영웅 " + pity.epicCount + "/" + pityEpicLimit + " · 전설 " + pity.legendaryCount + "/" + pityLegendaryLimit, NamedTextColor.AQUA),
                        Component.empty(),
                        plain("▶ 클릭하여 각인 뽑기 열기", NamedTextColor.GREEN)
                )
        ));

        // 슬롯 15: 장비 수리
        List<Component> repLore = new ArrayList<>();
        long repairCost = calculateRepairCost(target);
        if (target == null) {
            repLore.add(plain("먼저 수리할 장비를 선택하세요!", NamedTextColor.GRAY));
        } else if (repairCost <= 0L) {
            repLore.add(plain("내구도가 이미 가득 차 있습니다!", NamedTextColor.GREEN));
        } else {
            repLore.add(plain("수리 비용: " + formatMoney(repairCost), NamedTextColor.YELLOW));
            repLore.add(plain("강화·각인을 안전하게 유지하며 수리합니다.", NamedTextColor.GRAY));
            repLore.add(Component.empty());
            repLore.add(plain("▶ 클릭하여 즉시 수리", NamedTextColor.GREEN));
        }
        inv.setItem(15, simpleIcon(Material.IRON_INGOT, plainBold("장비 수리", NamedTextColor.WHITE), repLore));

        // 슬롯 29: 하락 방지권 구매
        int pCount = countTickets(player, protectTicketKey);
        inv.setItem(29, simpleIcon(
                Material.AMETHYST_SHARD,
                plainBold("강화 하락 방지권 구매", NamedTextColor.LIGHT_PURPLE),
                List.of(
                        plain("가격: 1장 " + formatMoney(protectTicketPrice), NamedTextColor.GOLD),
                        plain("보유 수량: " + pCount + "장", NamedTextColor.AQUA),
                        plain("+7 시도부터 수학적으로 무조건 이득!", NamedTextColor.YELLOW),
                        Component.empty(),
                        plain("▶ 좌클릭: 1장 구매 / Shift+좌클릭: 5장 구매", NamedTextColor.GREEN)
                )
        ));

        // 슬롯 31: 내 지갑
        inv.setItem(31, simpleIcon(
                Material.SUNFLOWER,
                plainBold("내 지갑 & 재료", NamedTextColor.YELLOW),
                List.of(
                        plain("연동 경제: " + getEconomyName(), NamedTextColor.GRAY),
                        plain("보유 잔고: " + formatMoney(getBalance(player)), NamedTextColor.GREEN),
                        plain("경험치 레벨: Lv." + player.getLevel(), NamedTextColor.AQUA),
                        plain("뽑기권: " + tickets + "장 | 방지권: " + pCount + "장", NamedTextColor.GOLD)
                )
        ));

        // 슬롯 33: 확률표
        inv.setItem(33, simpleIcon(
                Material.BOOK,
                plainBold("강화 · 각인 확률표", NamedTextColor.AQUA),
                List.of(plain("0~+10 비용·확률·보상과 각인 풀을 봅니다.", NamedTextColor.GRAY))
        ));

        inv.setItem(40, simpleIcon(Material.BARRIER, plain("닫기", NamedTextColor.RED), List.of()));
    }

    private void renderEnhanceGui(ForgeGuiHolder holder, Player player) {
        Inventory inv = holder.getInventory();
        inv.clear();
        fillBackground(inv, Material.GRAY_STAINED_GLASS_PANE);

        ItemStack target = getTargetItem(player);
        inv.setItem(4, buildTargetPreview(target, true));
        if (target == null) {
            inv.setItem(30, simpleIcon(Material.OAK_DOOR, plain("◀ 대장간으로", NamedTextColor.YELLOW), List.of()));
            return;
        }

        int cur = getEnhanceLevel(target);
        EquipCategory cat = getEquipCategory(target);

        if (cur >= 10) {
            inv.setItem(13, simpleIcon(Material.GOLD_BLOCK, plainBold("★ 최고 강화 달성 (+10) ★", NamedTextColor.GOLD),
                    List.of(plain(describeLevelTraits(cat, target.getType(), 10), NamedTextColor.YELLOW))));
            inv.setItem(22, simpleIcon(Material.BARRIER, plain("더 이상 강화할 수 없습니다", NamedTextColor.GRAY), List.of()));
        } else {
            LevelRule rule = levelRules.get(cur + 1);
            boolean useProtect = protectToggleMap.getOrDefault(player.getUniqueId(), false);
            int pTickets = countTickets(player, protectTicketKey);

            inv.setItem(12, simpleIcon(
                    Material.EXPERIENCE_BOTTLE,
                    plainBold("+" + cur + " → +" + (cur + 1) + " 강화 정보", NamedTextColor.AQUA),
                    List.of(
                            plain("비용: " + formatMoney(rule.cost), NamedTextColor.GOLD),
                            plain("성공 확률: " + pct(rule.success), NamedTextColor.GREEN),
                            plain("유지 확률: " + pct(rule.keep), NamedTextColor.YELLOW),
                            plain("하락 확률: " + (rule.down > 0 ? pct(rule.down) : "없음 (안전!)"), rule.down > 0 ? NamedTextColor.RED : NamedTextColor.GRAY),
                            Component.empty(),
                            plain("다음 단계 효과:", NamedTextColor.GRAY),
                            plain(describeLevelTraits(cat, target.getType(), cur + 1), NamedTextColor.YELLOW)
                    )
            ));

            List<Component> pLore = new ArrayList<>();
            pLore.add(plain("보유 하락 방지권: " + pTickets + "장", NamedTextColor.AQUA));
            if (rule.down <= 0.0) {
                pLore.add(plain("현재 단계는 하락 확률이 없어 소모되지 않습니다!", NamedTextColor.GREEN));
            } else {
                pLore.add(plain("ON 시 시도할 때 방지권 1장을 소모해 하락을 막습니다.", NamedTextColor.GRAY));
                pLore.add(plain(cur + 1 >= 7 ? "★ 추천: +7부터는 ON이 무조건 이득!" : "참고: +7부터 사용을 권장합니다.",
                        cur + 1 >= 7 ? NamedTextColor.GOLD : NamedTextColor.DARK_GRAY));
            }
            pLore.add(Component.empty());
            pLore.add(plain("▶ 클릭하여 ON / OFF 전환", NamedTextColor.YELLOW));
            inv.setItem(14, simpleIcon(
                    useProtect ? Material.LIME_DYE : Material.GRAY_DYE,
                    plainBold("하락 방지권 자동 사용: " + (useProtect ? "ON" : "OFF"),
                            useProtect ? NamedTextColor.GREEN : NamedTextColor.GRAY),
                    pLore
            ));

            inv.setItem(22, simpleIcon(
                    Material.GOLD_BLOCK,
                    plainBold("[ 지금 +" + (cur + 1) + " 강화 도전! ]", NamedTextColor.GOLD),
                    List.of(
                            plain("결제: " + formatMoney(rule.cost), NamedTextColor.YELLOW),
                            plain("방지권 사용: " + (rule.down > 0 && useProtect ? "1장 소모 예정" : "미사용"),
                                    rule.down > 0 && useProtect ? NamedTextColor.LIGHT_PURPLE : NamedTextColor.GRAY)
                    )
            ));
        }

        inv.setItem(30, simpleIcon(Material.OAK_DOOR, plain("◀ 대장간으로", NamedTextColor.YELLOW), List.of()));
        inv.setItem(31, simpleIcon(Material.SUNFLOWER, plainBold("내 잔고: " + formatMoney(getBalance(player)), NamedTextColor.GREEN), List.of()));
    }

    private void renderGachaGui(ForgeGuiHolder holder, Player player) {
        Inventory inv = holder.getInventory();
        inv.clear();
        fillBackground(inv, Material.GRAY_STAINED_GLASS_PANE);

        ItemStack target = getTargetItem(player);
        inv.setItem(4, buildTargetPreview(target, true));
        if (target == null) {
            inv.setItem(30, simpleIcon(Material.OAK_DOOR, plain("◀ 대장간으로", NamedTextColor.YELLOW), List.of()));
            return;
        }

        int tickets = countTickets(player, forgeTicketKey);
        PityData pity = getPity(player.getUniqueId());
        String costDesc = tickets > 0 ? "각인 뽑기권 1장 소모 (보유 " + tickets + "장)"
                : (formatMoney(gachaCostMoney) + " + Lv." + gachaCostLevels);

        Imprint i1 = getImprint(target, 1);
        inv.setItem(11, simpleIcon(
                Material.PURPLE_STAINED_GLASS_PANE,
                plainBold("각인 슬롯 1 뽑기", NamedTextColor.LIGHT_PURPLE),
                List.of(
                        formatImprintLine(1, i1, true),
                        Component.empty(),
                        plain("비용: " + costDesc, NamedTextColor.YELLOW),
                        plain("▶ 클릭하여 1번 칸 각인 뽑기", NamedTextColor.GREEN)
                )
        ));

        boolean unlocked2 = isSlot2Unlocked(target);
        if (!unlocked2) {
            inv.setItem(15, simpleIcon(
                    Material.RED_STAINED_GLASS_PANE,
                    plainBold("각인 슬롯 2 잠김", NamedTextColor.RED),
                    List.of(
                            plain("장비를 +4로 강화하면 자동 해금됩니다!", NamedTextColor.GRAY),
                            plain("또는 " + formatMoney(slot2UnlockPrice) + "으로 즉시 해금 가능!", NamedTextColor.YELLOW),
                            Component.empty(),
                            plain("▶ 클릭하여 2번 슬롯 해금", NamedTextColor.GREEN)
                    )
            ));
        } else {
            Imprint i2 = getImprint(target, 2);
            inv.setItem(15, simpleIcon(
                    Material.YELLOW_STAINED_GLASS_PANE,
                    plainBold("각인 슬롯 2 뽑기", NamedTextColor.GOLD),
                    List.of(
                            formatImprintLine(2, i2, true),
                            Component.empty(),
                            plain("비용: " + costDesc, NamedTextColor.YELLOW),
                            plain("▶ 클릭하여 2번 칸 각인 뽑기", NamedTextColor.GREEN)
                    )
            ));
        }

        inv.setItem(22, simpleIcon(
                Material.BOOK,
                plainBold("각인 확률 & 천장 안내", NamedTextColor.AQUA),
                List.of(
                        plain("일반 55% · 희귀 30% · 영웅 12% · 전설 3%", NamedTextColor.WHITE),
                        plain("영웅 천장: " + pity.epicCount + " / " + pityEpicLimit, NamedTextColor.LIGHT_PURPLE),
                        plain("전설 천장: " + pity.legendaryCount + " / " + pityLegendaryLimit, NamedTextColor.GOLD),
                        plain("※ 뽑은 후 [유지 vs 교체]를 직접 선택합니다!", NamedTextColor.GREEN)
                )
        ));

        inv.setItem(30, simpleIcon(Material.OAK_DOOR, plain("◀ 대장간으로", NamedTextColor.YELLOW), List.of()));
        inv.setItem(31, simpleIcon(Material.SUNFLOWER, plainBold("내 지갑", NamedTextColor.YELLOW),
                List.of(
                        plain("잔고: " + formatMoney(getBalance(player)), NamedTextColor.GREEN),
                        plain("경험치: Lv." + player.getLevel() + " | 뽑기권: " + tickets + "장", NamedTextColor.AQUA)
                )));
    }

    private void renderGachaConfirmGui(ForgeGuiHolder holder, Player player) {
        Inventory inv = holder.getInventory();
        inv.clear();
        fillBackground(inv, Material.BLACK_STAINED_GLASS_PANE);

        PendingGacha pending = pendingGachaMap.get(player.getUniqueId());
        if (pending == null) {
            openMainGui(player);
            return;
        }

        String oldText = (pending.previousImprint == null) ? "비어 있음"
                : ("[" + pending.previousImprint.rarity.label + "] " + pending.previousImprint.label);

        inv.setItem(11, simpleIcon(
                Material.SHIELD,
                plainBold("[ 현재 각인 유지 ]", NamedTextColor.GRAY),
                List.of(
                        plain("기존 각인: " + oldText, NamedTextColor.WHITE),
                        pending.previousImprint != null ? plain(pending.previousImprint.desc, NamedTextColor.GRAY) : Component.empty(),
                        Component.empty(),
                        plain("▶ 클릭하여 기존 각인 유지 (새 각인 폐기)", NamedTextColor.YELLOW)
                )
        ));

        Imprint rolled = pending.rolledImprint;
        Material mat = switch (rolled.rarity) {
            case LEGENDARY -> Material.NETHER_STAR;
            case EPIC -> Material.AMETHYST_CLUSTER;
            case RARE -> Material.DIAMOND;
            default -> Material.IRON_NUGGET;
        };
        ItemStack icon = simpleIcon(
                mat,
                plainBold("[" + rolled.rarity.label + "] " + rolled.label, rolled.rarity.color),
                List.of(
                        plain("효과: " + rolled.desc, NamedTextColor.WHITE),
                        plain("장착 위치: 각인 슬롯 " + pending.imprintSlot, NamedTextColor.GRAY),
                        pending.triggeredPity ? plain("★ 천장 확정 보상!", NamedTextColor.GOLD) : Component.empty()
                )
        );
        ItemMeta m = icon.getItemMeta();
        if (m != null) {
            m.setEnchantmentGlintOverride(true);
            icon.setItemMeta(m);
        }
        inv.setItem(13, icon);

        inv.setItem(15, simpleIcon(
                Material.LIME_STAINED_GLASS_PANE,
                plainBold("[ 새 각인 장착! ]", NamedTextColor.GREEN),
                List.of(
                        plain("적용: [" + rolled.rarity.label + "] " + rolled.label, rolled.rarity.color),
                        plain("효과: " + rolled.desc, NamedTextColor.WHITE),
                        Component.empty(),
                        plain("▶ 클릭하여 장비에 즉시 장착!", NamedTextColor.GREEN)
                )
        ));
    }

    private void renderGuideGui(ForgeGuiHolder holder, Player player) {
        Inventory inv = holder.getInventory();
        inv.clear();
        fillBackground(inv, Material.GRAY_STAINED_GLASS_PANE);

        List<Component> enhLore = new ArrayList<>();
        for (int lvl = 1; lvl <= 10; lvl++) {
            LevelRule r = levelRules.get(lvl);
            enhLore.add(plain("+" + lvl + "  ", NamedTextColor.GOLD)
                    .append(plain(formatMoney(r.cost) + "  (" + pct(r.success) + "/" + pct(r.keep) + "/" + pct(r.down) + ")", NamedTextColor.WHITE)));
        }
        enhLore.add(plain("순서: 성공 / 유지 / 하락", NamedTextColor.DARK_GRAY));
        inv.setItem(11, simpleIcon(Material.ANVIL, plainBold("강화 비용 · 확률 (+1~+10)", NamedTextColor.AQUA), enhLore));

        inv.setItem(13, simpleIcon(Material.AMETHYST_SHARD, plainBold("하락 방지권 안내", NamedTextColor.LIGHT_PURPLE), List.of(
                plain("가격: " + formatMoney(protectTicketPrice), NamedTextColor.GOLD),
                plain("+5 이상 시도 시 ON이면 1장 소모", NamedTextColor.GRAY),
                plain("실패로 단계 하락할 때 현재 단계 유지!", NamedTextColor.AQUA),
                plain("수학적으로 +7 시도부터 무조건 이득!", NamedTextColor.YELLOW)
        )));

        List<Component> gLore = List.of(
                plain("일반 55% · 희귀 30% · 영웅 12% · 전설 3%", NamedTextColor.WHITE),
                plain("천장: " + pityEpicLimit + "회 영웅 확정 / " + pityLegendaryLimit + "회 전설 확정", NamedTextColor.GOLD),
                plain("도구: 행운 I~III / 섬손 / 광맥탐지 / 광석 2배", NamedTextColor.GREEN),
                plain("무기: 발화 / 약탈 I~III / 관통 / 전리품 2배", NamedTextColor.RED),
                plain("방어: 낙하감쇠 / 호흡 / 물갈퀴 / 불굴 생존", NamedTextColor.AQUA),
                plain("낚싯대: 바다의 행운 I~III / 입질감지 / 전설 2배", NamedTextColor.LIGHT_PURPLE)
        );
        inv.setItem(15, simpleIcon(Material.NETHER_STAR, plainBold("각인 뽑기 요약", NamedTextColor.LIGHT_PURPLE), gLore));

        inv.setItem(22, simpleIcon(Material.OAK_DOOR, plain("◀ 대장간으로", NamedTextColor.YELLOW), List.of()));
    }

    private ItemStack buildTargetPreview(ItemStack target, boolean showHint) {
        if (target == null) {
            return simpleIcon(
                    Material.GRAY_STAINED_GLASS_PANE,
                    plainBold("선택된 장비 없음", NamedTextColor.GRAY),
                    List.of(
                            plain("아래 인벤토리에서 강화·각인할 장비를", NamedTextColor.YELLOW),
                            plain("클릭해서 선택하세요!", NamedTextColor.YELLOW),
                            plain("(도구 / 무기 / 방어구 / 낚싯대)", NamedTextColor.DARK_GRAY)
                    )
            );
        }
        ItemStack copy = target.clone();
        ItemMeta meta = copy.getItemMeta();
        if (meta != null && showHint) {
            List<Component> lore = meta.hasLore() ? new ArrayList<>(meta.lore()) : new ArrayList<>();
            lore.add(Component.empty());
            lore.add(plain("※ 다른 장비를 인벤토리에서 클릭하면 대상이 바뀝니다.", NamedTextColor.DARK_GRAY));
            meta.lore(lore);
            copy.setItemMeta(meta);
        }
        return copy;
    }

    // =========================================================================
    // GUI 클릭 이벤트 처리 & 실행 로직
    // =========================================================================

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof ForgeGuiHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof ForgeGuiHolder holder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getClick() == ClickType.DOUBLE_CLICK) return;

        // 하단 인벤토리 클릭으로 대상 장비 즉시 교체 (결과 선택 창 제외)
        if (event.getClickedInventory() != null
                && event.getClickedInventory().equals(event.getView().getBottomInventory())) {
            if (holder.type == GuiType.GACHA_CONFIRM) return;
            int invSlot = event.getSlot();
            ItemStack clicked = player.getInventory().getItem(invSlot);
            if (getEquipCategory(clicked) != null) {
                selectedSlots.put(player.getUniqueId(), invSlot);
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.3f);
                refreshHolder(holder, player);
            }
            return;
        }

        if (event.getClickedInventory() == null
                || !event.getClickedInventory().equals(event.getView().getTopInventory())) return;

        int slot = event.getSlot();
        switch (holder.type) {
            case MAIN -> {
                switch (slot) {
                    case 11 -> openEnhanceGui(player);
                    case 13 -> openGachaGui(player);
                    case 15 -> {
                        handleRepair(player);
                        renderMainGui(holder, player);
                    }
                    case 29 -> {
                        handleBuyProtect(player, event.getClick() == ClickType.SHIFT_LEFT ? 5 : 1);
                        renderMainGui(holder, player);
                    }
                    case 33 -> openGuideGui(player);
                    case 40 -> player.closeInventory();
                    default -> {
                    }
                }
            }
            case ENHANCE -> {
                switch (slot) {
                    case 14 -> {
                        boolean cur = protectToggleMap.getOrDefault(player.getUniqueId(), false);
                        protectToggleMap.put(player.getUniqueId(), !cur);
                        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, cur ? 0.9f : 1.3f);
                        renderEnhanceGui(holder, player);
                    }
                    case 22 -> {
                        handleEnhanceAttempt(player);
                        renderEnhanceGui(holder, player);
                    }
                    case 30 -> openMainGui(player);
                    default -> {
                    }
                }
            }
            case GACHA -> {
                switch (slot) {
                    case 11 -> handleGachaRoll(player, 1);
                    case 15 -> {
                        ItemStack t = getTargetItem(player);
                        if (t != null && !isSlot2Unlocked(t)) {
                            handleUnlockSlot2(player);
                            renderGachaGui(holder, player);
                        } else {
                            handleGachaRoll(player, 2);
                        }
                    }
                    case 30 -> openMainGui(player);
                    default -> {
                    }
                }
            }
            case GACHA_CONFIRM -> {
                if (slot == 11) {
                    pendingGachaMap.remove(player.getUniqueId());
                    player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 0.9f);
                    player.sendMessage(Component.text("[각인] 기존 각인을 그대로 유지했습니다.", NamedTextColor.GRAY));
                    openGachaGui(player);
                } else if (slot == 15) {
                    handleEquipPendingGacha(player);
                }
            }
            case GUIDE -> {
                if (slot == 22) openMainGui(player);
            }
        }
    }

    private void refreshHolder(ForgeGuiHolder holder, Player player) {
        switch (holder.type) {
            case MAIN -> renderMainGui(holder, player);
            case ENHANCE -> renderEnhanceGui(holder, player);
            case GACHA -> renderGachaGui(holder, player);
            case GACHA_CONFIRM -> renderGachaConfirmGui(holder, player);
            case GUIDE -> renderGuideGui(holder, player);
        }
    }

    private void handleBuyProtect(Player player, int count) {
        double cost = (double) protectTicketPrice * count;
        EconomyResult res = withdraw(player, cost);
        if (!res.success()) {
            player.sendMessage(errorMsg("잔고가 부족합니다! 필요: " + formatMoney(cost)));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1.0f);
            return;
        }
        Map<Integer, ItemStack> left = player.getInventory().addItem(createProtectTicket(count));
        for (ItemStack drop : left.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), drop);
        }
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1.25f);
        player.sendMessage(Component.text("[대장간] ", NamedTextColor.LIGHT_PURPLE)
                .append(plain("강화 하락 방지권 " + count + "장 구매 완료! (" + formatMoney(cost) + ")", NamedTextColor.GREEN)));
    }

    private long calculateRepairCost(ItemStack item) {
        if (item == null || !(item.getItemMeta() instanceof Damageable dmg)) return 0L;
        int damage = dmg.getDamage();
        int max = item.getType().getMaxDurability();
        if (damage <= 0 || max <= 0) return 0L;
        String n = item.getType().name();
        long full = n.startsWith("NETHERITE_") ? 8_000L
                : (n.startsWith("DIAMOND_") ? 4_000L : (n.startsWith("IRON_") ? 2_000L : 1_000L));
        return Math.max(500L, Math.round((damage / (double) max) * full));
    }

    private void handleRepair(Player player) {
        ItemStack target = getTargetItem(player);
        long cost = calculateRepairCost(target);
        if (target == null || cost <= 0L) {
            player.sendMessage(errorMsg("수리할 내구도가 있는 장비를 선택하세요."));
            return;
        }
        EconomyResult res = withdraw(player, cost);
        if (!res.success()) {
            player.sendMessage(errorMsg("잔고가 부족합니다! 필요: " + formatMoney(cost)));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1.0f);
            return;
        }
        ItemMeta meta = target.getItemMeta();
        if (meta instanceof Damageable dmg) {
            dmg.setDamage(0);
            target.setItemMeta(meta);
        }
        player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_USE, 0.75f, 1.15f);
        player.sendMessage(Component.text("[수리 완료] ", NamedTextColor.GREEN)
                .append(plain("내구도를 100% 복구했습니다! (-" + formatMoney(cost) + ")", NamedTextColor.WHITE)));
    }

    private void handleEnhanceAttempt(Player player) {
        ItemStack target = getTargetItem(player);
        if (target == null) {
            player.sendMessage(errorMsg("선택된 장비가 사라졌습니다."));
            return;
        }
        int cur = getEnhanceLevel(target);
        if (cur >= 10) return;

        LevelRule rule = levelRules.get(cur + 1);
        boolean useProtect = rule.down > 0.0 && protectToggleMap.getOrDefault(player.getUniqueId(), false);
        if (useProtect && countTickets(player, protectTicketKey) < 1) {
            player.sendMessage(errorMsg("하락 방지권이 부족합니다! 방지권을 구매하거나 OFF로 변경하세요."));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1.0f);
            return;
        }
        EconomyResult pay = withdraw(player, rule.cost);
        if (!pay.success()) {
            player.sendMessage(errorMsg("잔고가 부족합니다! 필요: " + formatMoney(rule.cost)));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1.0f);
            return;
        }
        if (useProtect) {
            consumeTicket(player, protectTicketKey, 1);
        }

        double roll = ThreadLocalRandom.current().nextDouble();
        Imprint i1 = getImprint(target, 1);
        Imprint i2 = getImprint(target, 2);
        boolean unlocked2 = isSlot2Unlocked(target);

        if (roll < rule.success) {
            int next = cur + 1;
            applyEnhancementsToItem(target, next, i1, i2, unlocked2 || next >= 4);
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.85f, 1.15f + next * 0.04f);
            player.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, player.getLocation().add(0, 1.2, 0), 18, 0.5, 0.5, 0.5, 0.05);
            player.sendMessage(Component.text("[강화 성공!] ", NamedTextColor.GREEN, TextDecoration.BOLD)
                    .append(plain("장비가 ", NamedTextColor.WHITE))
                    .append(plainBold("+" + next, NamedTextColor.GOLD))
                    .append(plain(" 단계로 상승했습니다!" + (next == 4 ? " (각인 2번 슬롯 자동 해금!)" : ""), NamedTextColor.AQUA)));

            if (next >= 10) {
                Title title = Title.title(
                        plainBold("+10 전설 강화 탄생!", NamedTextColor.GOLD),
                        plain(player.getName() + "님의 대장간 걸작!", NamedTextColor.YELLOW),
                        Title.Times.times(Duration.ofMillis(400), Duration.ofSeconds(3), Duration.ofMillis(700))
                );
                Bukkit.broadcast(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.GOLD));
                Bukkit.broadcast(Component.text("[대장간 전설] ", NamedTextColor.GOLD, TextDecoration.BOLD)
                        .append(plain(player.getName() + "님이 ", NamedTextColor.WHITE))
                        .append(plainBold("+10 최고 강화 장비", NamedTextColor.YELLOW))
                        .append(plain("를 완성했습니다!", NamedTextColor.GREEN)));
                Bukkit.broadcast(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.GOLD));
                for (Player online : Bukkit.getOnlinePlayers()) {
                    online.playSound(online.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.65f, 1.0f);
                }
                player.showTitle(title);
            }
        } else if (roll < rule.success + rule.keep) {
            player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_LAND, 0.6f, 0.9f);
            player.sendMessage(Component.text("[강화 유지] ", NamedTextColor.YELLOW)
                    .append(plain("아쉽지만 단계가 +" + cur + "로 유지되었습니다.", NamedTextColor.GRAY)));
        } else if (useProtect) {
            player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_LAND, 0.7f, 1.35f);
            player.sendMessage(Component.text("[하락 방어!] ", NamedTextColor.LIGHT_PURPLE, TextDecoration.BOLD)
                    .append(plain("방지권이 강화 하락을 막아 +" + cur + "를 지켜냈습니다!", NamedTextColor.AQUA)));
        } else {
            int next = Math.max(0, cur - 1);
            applyEnhancementsToItem(target, next, i1, i2, unlocked2);
            player.playSound(player.getLocation(), Sound.ENTITY_ITEM_BREAK, 0.8f, 0.8f);
            player.sendMessage(Component.text("[강화 하락...] ", NamedTextColor.RED, TextDecoration.BOLD)
                    .append(plain("장비가 +" + next + " 단계로 하락했습니다.", NamedTextColor.GRAY)));
        }
        syncPlayerArmorModifiers(player);
    }

    private void handleUnlockSlot2(Player player) {
        ItemStack target = getTargetItem(player);
        if (target == null || isSlot2Unlocked(target)) return;
        EconomyResult res = withdraw(player, slot2UnlockPrice);
        if (!res.success()) {
            player.sendMessage(errorMsg("잔고가 부족합니다! 필요: " + formatMoney(slot2UnlockPrice)));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1.0f);
            return;
        }
        applyEnhancementsToItem(target, getEnhanceLevel(target), getImprint(target, 1), getImprint(target, 2), true);
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.75f, 1.4f);
        player.sendMessage(Component.text("[해금 완료!] ", NamedTextColor.GOLD)
                .append(plain("각인 2번 슬롯이 열렸습니다!", NamedTextColor.GREEN)));
    }

    private void handleGachaRoll(Player player, int imprintSlot) {
        ItemStack target = getTargetItem(player);
        Integer invSlot = selectedSlots.get(player.getUniqueId());
        if (target == null || invSlot == null) {
            player.sendMessage(errorMsg("각인할 장비를 먼저 선택해 주세요."));
            return;
        }
        if (imprintSlot == 2 && !isSlot2Unlocked(target)) {
            player.sendMessage(errorMsg("각인 2번 슬롯이 아직 잠겨 있습니다!"));
            return;
        }

        boolean usedTicket = false;
        if (countTickets(player, forgeTicketKey) >= 1) {
            consumeTicket(player, forgeTicketKey, 1);
            usedTicket = true;
        } else {
            if (player.getLevel() < gachaCostLevels) {
                player.sendMessage(errorMsg("경험치가 부족합니다! 필요: Lv." + gachaCostLevels + " (또는 각인 뽑기권 1장)"));
                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1.0f);
                return;
            }
            EconomyResult res = withdraw(player, gachaCostMoney);
            if (!res.success()) {
                player.sendMessage(errorMsg("잔고가 부족합니다! 필요: " + formatMoney(gachaCostMoney) + " (또는 각인 뽑기권 1장)"));
                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1.0f);
                return;
            }
            player.setLevel(Math.max(0, player.getLevel() - gachaCostLevels));
        }

        PityData pity = getPity(player.getUniqueId());
        boolean hitPity = false;
        Rarity rarity;

        if (pity.legendaryCount + 1 >= pityLegendaryLimit) {
            rarity = Rarity.LEGENDARY;
            hitPity = true;
        } else if (pity.epicCount + 1 >= pityEpicLimit) {
            rarity = Rarity.EPIC;
            hitPity = true;
        } else {
            double r = ThreadLocalRandom.current().nextDouble();
            double sum = chanceCommon + chanceRare + chanceEpic + chanceLegendary;
            double nr = (sum > 0.0) ? (r * sum) : r;
            if (nr < chanceLegendary) rarity = Rarity.LEGENDARY;
            else if (nr < chanceLegendary + chanceEpic) rarity = Rarity.EPIC;
            else if (nr < chanceLegendary + chanceEpic + chanceRare) rarity = Rarity.RARE;
            else rarity = Rarity.COMMON;
        }

        pity.totalRolls += 1;
        if (rarity == Rarity.LEGENDARY) {
            pity.legendaryCount = 0;
            pity.epicCount = 0;
        } else if (rarity == Rarity.EPIC) {
            pity.legendaryCount += 1;
            pity.epicCount = 0;
        } else {
            pity.legendaryCount += 1;
            pity.epicCount += 1;
        }
        dataDirty = true;

        EquipCategory cat = getEquipCategory(target);
        List<Imprint> pool = Imprint.poolFor(cat, rarity);
        Imprint rolled = pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
        String uid = ensureForgeUid(target);

        pendingGachaMap.put(player.getUniqueId(), new PendingGacha(
                invSlot, uid, imprintSlot, getImprint(target, imprintSlot), rolled, hitPity
        ));

        player.playSound(player.getLocation(),
                rarity == Rarity.LEGENDARY ? Sound.UI_TOAST_CHALLENGE_COMPLETE
                        : (rarity == Rarity.EPIC ? Sound.ENTITY_PLAYER_LEVELUP : Sound.ENTITY_EXPERIENCE_ORB_PICKUP),
                0.75f, rarity == Rarity.LEGENDARY ? 1.0f : 1.3f);
        player.sendMessage(Component.text("[각인 뽑기] ", NamedTextColor.LIGHT_PURPLE)
                .append(plain((usedTicket ? "(뽑기권 사용) " : "") + "결과: ", NamedTextColor.GRAY))
                .append(plainBold("[" + rolled.rarity.label + "] " + rolled.label, rolled.rarity.color))
                .append(plain(hitPity ? " ★ 천장 확정!" : "", NamedTextColor.GOLD)));

        openGachaConfirmGui(player);
    }

    private void handleEquipPendingGacha(Player player) {
        PendingGacha pending = pendingGachaMap.remove(player.getUniqueId());
        if (pending == null) {
            openMainGui(player);
            return;
        }
        ItemStack found = findItemByUid(player, pending.itemUid);
        if (found == null) {
            player.sendMessage(errorMsg("장비를 인벤토리에서 찾을 수 없어 장착을 취소했습니다."));
            openMainGui(player);
            return;
        }
        Imprint i1 = (pending.imprintSlot == 1) ? pending.rolledImprint : getImprint(found, 1);
        Imprint i2 = (pending.imprintSlot == 2) ? pending.rolledImprint : getImprint(found, 2);
        applyEnhancementsToItem(found, getEnhanceLevel(found), i1, i2, isSlot2Unlocked(found));

        player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_USE, 0.7f, 1.3f);
        player.sendMessage(Component.text("[장착 완료!] ", NamedTextColor.GREEN)
                .append(plain("슬롯 " + pending.imprintSlot + " → ", NamedTextColor.GRAY))
                .append(plainBold("[" + pending.rolledImprint.rarity.label + "] " + pending.rolledImprint.label,
                        pending.rolledImprint.rarity.color)));
        openGachaGui(player);
    }

    private ItemStack findItemByUid(Player player, String uid) {
        if (uid == null || uid.isBlank()) return null;
        for (ItemStack slot : player.getInventory().getStorageContents()) {
            if (slot == null || !slot.hasItemMeta()) continue;
            if (uid.equals(slot.getItemMeta().getPersistentDataContainer().get(forgeUidKey, PersistentDataType.STRING))) {
                return slot;
            }
        }
        return null;
    }

    // =========================================================================
    // 접속 / 종료
    // =========================================================================

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        if (!usingVault && !internalBalances.containsKey(p.getUniqueId())) {
            internalBalances.put(p.getUniqueId(), internalStartingBalance);
            dataDirty = true;
        }
        syncPlayerArmorModifiers(p);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        clearArmorModifiers(event.getPlayer());
        selectedSlots.remove(uuid);
        protectToggleMap.remove(uuid);
        playerLastFace.remove(uuid);
        activeAreaMiners.remove(uuid);
    }

    // =========================================================================
    // 명령어 처리 (/대장간, /대장간npc, /대장간관리)
    // =========================================================================

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        return switch (command.getName().toLowerCase(Locale.ROOT)) {
            case "forge" -> handleForgeCmd(sender);
            case "forgenpc" -> handleNpcCmd(sender, args);
            case "forgeadmin" -> handleAdminCmd(sender, args);
            default -> false;
        };
    }

    private boolean handleForgeCmd(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(errorMsg("게임 내 플레이어만 대장간을 열 수 있습니다."));
            return true;
        }
        if (!allowUserCommand) {
            player.sendMessage(Component.text("[대장간] ", NamedTextColor.GOLD)
                    .append(plain("마을의 대장장이 NPC를 우클릭하여 이용해 주세요!", NamedTextColor.YELLOW)));
            if (player.hasPermission("customforge.admin")) {
                player.sendMessage(Component.text("  (OP 안내: /대장간npc 소환 또는 config.yml의 npc.allow-user-command: true)", NamedTextColor.GRAY));
            }
            return true;
        }
        selectDefaultHeldSlot(player);
        openForgeEntry(player);
        return true;
    }

    private boolean handleNpcCmd(CommandSender sender, String[] args) {
        if (!sender.hasPermission("customforge.admin")) {
            sender.sendMessage(errorMsg("OP 전용 명령어입니다."));
            return true;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage(errorMsg("게임 내 플레이어만 NPC를 소환·제거할 수 있습니다."));
            return true;
        }
        if (args.length == 0) {
            player.sendMessage(errorMsg("사용법: /대장간npc <소환|제거>"));
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "spawn", "소환" -> spawnForgeNpc(player);
            case "remove", "제거" -> removeLookedForgeNpc(player);
            default -> player.sendMessage(errorMsg("사용법: /대장간npc <소환|제거>"));
        }
        return true;
    }

    private boolean handleAdminCmd(CommandSender sender, String[] args) {
        if (!sender.hasPermission("customforge.admin")) {
            sender.sendMessage(errorMsg("OP 전용 명령어입니다."));
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage(errorMsg("사용법: /대장간관리 <리로드|뽑기권지급|방지권지급|강화설정>"));
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "reload", "리로드" -> {
                reloadConfig();
                loadSettings();
                loadLevelRules();
                sender.sendMessage(Component.text("[관리자] CustomForge config.yml을 다시 불러왔습니다.", NamedTextColor.GREEN));
            }
            case "ticket", "뽑기권지급" -> {
                if (!(sender instanceof Player player)) return true;
                int n = parseCount(args, 1);
                player.getInventory().addItem(createForgeTicket(n));
                player.sendMessage(Component.text("[관리자] 각인 뽑기권 " + n + "장 지급 완료!", NamedTextColor.GREEN));
            }
            case "protect", "방지권지급" -> {
                if (!(sender instanceof Player player)) return true;
                int n = parseCount(args, 1);
                player.getInventory().addItem(createProtectTicket(n));
                player.sendMessage(Component.text("[관리자] 하락 방지권 " + n + "장 지급 완료!", NamedTextColor.GREEN));
            }
            case "setlevel", "강화설정" -> {
                if (!(sender instanceof Player player)) return true;
                if (args.length < 2) {
                    player.sendMessage(errorMsg("사용법: /대장간관리 강화설정 <0~10>"));
                    return true;
                }
                ItemStack held = player.getInventory().getItemInMainHand();
                if (getEquipCategory(held) == null) {
                    player.sendMessage(errorMsg("손에 강화 가능한 장비를 들어 주세요!"));
                    return true;
                }
                int lvl = Math.max(0, Math.min(10, parseCount(args, 1)));
                applyEnhancementsToItem(held, lvl, getImprint(held, 1), getImprint(held, 2), isSlot2Unlocked(held) || lvl >= 4);
                syncPlayerArmorModifiers(player);
                player.sendMessage(Component.text("[관리자] 손에 든 장비를 +" + lvl + "로 설정했습니다!", NamedTextColor.GREEN));
            }
            default -> sender.sendMessage(errorMsg("사용법: /대장간관리 <리로드|뽑기권지급|방지권지급|강화설정>"));
        }
        return true;
    }

    private int parseCount(String[] args, int idx) {
        if (args.length <= idx) return 1;
        try {
            return Math.max(0, Math.min(64, Integer.parseInt(args[idx])));
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("customforge.admin")) return List.of();
        String name = command.getName().toLowerCase(Locale.ROOT);
        if (name.equals("forgenpc") && args.length == 1) {
            String p = args[0].toLowerCase(Locale.ROOT);
            return List.of("소환", "제거").stream().filter(s -> s.startsWith(p)).toList();
        }
        if (name.equals("forgeadmin")) {
            if (args.length == 1) {
                String p = args[0].toLowerCase(Locale.ROOT);
                return List.of("리로드", "뽑기권지급", "방지권지급", "강화설정").stream().filter(s -> s.startsWith(p)).toList();
            }
            if (args.length == 2 && (args[0].equals("강화설정") || args[0].equalsIgnoreCase("setlevel"))) {
                return List.of("0", "4", "5", "6", "7", "10");
            }
        }
        return List.of();
    }

    // =========================================================================
    // 공통 도우미
    // =========================================================================

    private void fillBackground(Inventory inv, Material mat) {
        ItemStack pane = simpleIcon(mat, Component.text(" "), List.of());
        for (int i = 0; i < inv.getSize(); i++) inv.setItem(i, pane);
    }

    private ItemStack simpleIcon(Material mat, Component name, List<Component> lore) {
        ItemStack stack = new ItemStack(mat);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(name);
            if (!lore.isEmpty()) meta.lore(lore);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private Component plain(String text, NamedTextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }

    private Component plainBold(String text, NamedTextColor color) {
        return Component.text(text, color, TextDecoration.BOLD).decoration(TextDecoration.ITALIC, false);
    }

    private Component errorMsg(String msg) {
        return Component.text("[오류] " + msg, NamedTextColor.RED);
    }

    private String formatNumber(long v) {
        return String.format(Locale.KOREA, "%,d", v);
    }

    private String formatMoney(double v) {
        if (usingVault && useVaultFormat) return VaultEconomyBridge.format(v);
        return formatNumber(Math.round(v)) + currencyUnit;
    }

    private String pct(double rate) {
        return Math.round(rate * 100.0) + "%";
    }

    private double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    // =========================================================================
    // 내부 데이터 모델 (강화 규칙 / 각인 풀 / 천장 / GUI)
    // =========================================================================

    private enum EquipCategory {
        TOOL, WEAPON, ARMOR, ROD
    }

    private enum Rarity {
        COMMON("일반", NamedTextColor.GRAY),
        RARE("희귀", NamedTextColor.AQUA),
        EPIC("영웅", NamedTextColor.LIGHT_PURPLE),
        LEGENDARY("전설", NamedTextColor.GOLD);

        final String label;
        final NamedTextColor color;

        Rarity(String label, NamedTextColor color) {
            this.label = label;
            this.color = color;
        }
    }

    private enum Imprint {
        // 도구 (곡괭이/도끼/삽/괭이)
        TOOL_EXP(EquipCategory.TOOL, Rarity.COMMON, "채광 숙련", "40% 확률 추가 경험치 +2"),
        TOOL_TOUGH(EquipCategory.TOOL, Rarity.COMMON, "내구 보강", "25% 확률 내구 소모 무효"),
        TOOL_FORTUNE_1(EquipCategory.TOOL, Rarity.RARE, "행운 I", "드롭 증가 (행운 I)"),
        TOOL_SILK(EquipCategory.TOOL, Rarity.RARE, "섬세한 손길 I", "원본 블럭 채굴"),
        TOOL_FORTUNE_2(EquipCategory.TOOL, Rarity.EPIC, "행운 II", "드롭 증가 (행운 II)"),
        TOOL_ORE_SENSE(EquipCategory.TOOL, Rarity.EPIC, "광맥 탐지", "광석 채굴 시 주변 탐지+성급함"),
        TOOL_FORTUNE_3(EquipCategory.TOOL, Rarity.LEGENDARY, "행운 III", "드롭 극대화 (행운 III)"),
        TOOL_DOUBLE_ORE(EquipCategory.TOOL, Rarity.LEGENDARY, "황금 곡괭이", "광석 10% 확률 드롭 2배"),

        // 무기 (검/활/석궁/삼지창/철퇴)
        WEP_KNOCKBACK(EquipCategory.WEAPON, Rarity.COMMON, "밀치기 I", "적 넉백 강화"),
        WEP_SMITE(EquipCategory.WEAPON, Rarity.COMMON, "언데드 강타", "언데드 상대 피해 +20%"),
        WEP_FIRE(EquipCategory.WEAPON, Rarity.RARE, "발화 / 화염 I", "적에게 화상 부여"),
        WEP_LOOTING_1(EquipCategory.WEAPON, Rarity.RARE, "약탈 I", "전리품 드롭 증가 I"),
        WEP_LOOTING_2(EquipCategory.WEAPON, Rarity.EPIC, "약탈 II", "전리품 드롭 증가 II"),
        WEP_PIERCE(EquipCategory.WEAPON, Rarity.EPIC, "방어 관통", "고정 추가 피해 +2.0"),
        WEP_LOOTING_3(EquipCategory.WEAPON, Rarity.LEGENDARY, "약탈 III", "전리품 드롭 극대화 III"),
        WEP_DOUBLE_LOOT(EquipCategory.WEAPON, Rarity.LEGENDARY, "풍요의 사냥", "처치 시 15% 전리품 2배"),

        // 방어구 (투구/흉갑/각반/부츠)
        ARM_THORNS(EquipCategory.ARMOR, Rarity.COMMON, "가시 I", "피격 시 반사 피해"),
        ARM_BLAST(EquipCategory.ARMOR, Rarity.COMMON, "폭발 보호 I", "폭발 피해 감소"),
        ARM_FEATHER_1(EquipCategory.ARMOR, Rarity.RARE, "가벼운 착지 I", "낙하 피해 감소 I"),
        ARM_FEATHER_2(EquipCategory.ARMOR, Rarity.RARE, "가벼운 착지 II", "낙하 피해 감소 II"),
        ARM_RESP_1(EquipCategory.ARMOR, Rarity.RARE, "호흡 I", "수중 호흡 증가 I"),
        ARM_RESP_2(EquipCategory.ARMOR, Rarity.RARE, "호흡 II", "수중 호흡 증가 II"),
        ARM_AQUA(EquipCategory.ARMOR, Rarity.RARE, "친수성", "수중 채광 속도 정상화"),
        ARM_FEATHER_3(EquipCategory.ARMOR, Rarity.EPIC, "가벼운 착지 III", "낙하 피해 감소 III"),
        ARM_RESP_3(EquipCategory.ARMOR, Rarity.EPIC, "호흡 III", "수중 호흡 극대화 III"),
        ARM_DEPTH(EquipCategory.ARMOR, Rarity.EPIC, "물갈퀴 II", "수중 이동 속도 증가"),
        ARM_FEATHER_4(EquipCategory.ARMOR, Rarity.LEGENDARY, "가벼운 착지 IV", "낙하 피해 극감 IV"),
        ARM_SECOND_CHANCE(EquipCategory.ARMOR, Rarity.LEGENDARY, "불굴의 생존", "치명상 생존 (쿨 5분)"),

        // 낚싯대
        ROD_ANTI_JUNK(EquipCategory.ROD, Rarity.COMMON, "어부의 눈썰미", "잡템 35% 물고기 전환+희귀+1%"),
        ROD_EXP(EquipCategory.ROD, Rarity.COMMON, "낚시 숙련", "낚시 추가 경험치 +4"),
        ROD_LUCK_1(EquipCategory.ROD, Rarity.RARE, "바다의 행운 I", "희귀 보정 +2%"),
        ROD_ALERT(EquipCategory.ROD, Rarity.RARE, "입질 감지", "입질 시 종소리+액션바 알림"),
        ROD_LUCK_2(EquipCategory.ROD, Rarity.EPIC, "바다의 행운 II", "대어 확률 +5%"),
        ROD_BIG_SENSE(EquipCategory.ROD, Rarity.EPIC, "대어 탐색", "대어 +5% · 희귀 +3%"),
        ROD_LUCK_3(EquipCategory.ROD, Rarity.LEGENDARY, "바다의 행운 III", "희귀 보정 +5%"),
        ROD_LEGEND_2X(EquipCategory.ROD, Rarity.LEGENDARY, "전설 어부의 축복", "MegaFish 전설 확률 2배!");

        final EquipCategory category;
        final Rarity rarity;
        final String label;
        final String desc;

        Imprint(EquipCategory category, Rarity rarity, String label, String desc) {
            this.category = category;
            this.rarity = rarity;
            this.label = label;
            this.desc = desc;
        }

        static Imprint fromName(String raw) {
            if (raw == null || raw.isBlank()) return null;
            try {
                return valueOf(raw.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return null;
            }
        }

        static List<Imprint> poolFor(EquipCategory cat, Rarity rarity) {
            List<Imprint> out = new ArrayList<>();
            for (Imprint imp : values()) {
                if (imp.category == cat && imp.rarity == rarity) out.add(imp);
            }
            return out;
        }
    }

    private enum GuiType {
        MAIN, ENHANCE, GACHA, GACHA_CONFIRM, GUIDE
    }

    private record LevelRule(int level, long cost, double success, double keep, double down) {
    }

    private record PendingGacha(int invSlot, String itemUid, int imprintSlot, Imprint previousImprint,
                                Imprint rolledImprint, boolean triggeredPity) {
    }

    private static final class PityData {
        int epicCount;
        int legendaryCount;
        int totalRolls;

        PityData(int epicCount, int legendaryCount, int totalRolls) {
            this.epicCount = epicCount;
            this.legendaryCount = legendaryCount;
            this.totalRolls = totalRolls;
        }
    }

    private static final class ForgeGuiHolder implements InventoryHolder {
        final GuiType type;
        private Inventory inventory;

        ForgeGuiHolder(GuiType type) {
            this.type = type;
        }

        void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}

