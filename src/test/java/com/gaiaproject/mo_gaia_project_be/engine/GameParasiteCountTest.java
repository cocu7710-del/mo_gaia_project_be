package com.gaiaproject.mo_gaia_project_be.engine;

import com.gaiaproject.mo_gaia_project_be.engine.model.GameState;
import com.gaiaproject.mo_gaia_project_be.engine.model.PlayerState;
import com.gaiaproject.mo_gaia_project_be.engine.rules.GameData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static com.gaiaproject.mo_gaia_project_be.engine.EngineTestSupport.completeSetup;
import static com.gaiaproject.mo_gaia_project_be.engine.EngineTestSupport.findHex;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** 란티다 기생 광산 — 땅 종류(소행성·가이아·행성 종류)에 따라 갈리는 카운트와 그에 걸린 점수에서는 제외 */
class GameParasiteCountTest {

    static GameData data;
    static GameEngine engine;

    @BeforeAll
    static void load() {
        data = GameData.load();
        engine = new GameEngine(data);
    }

    /** p1 란티다, p2 글린, p3 테란, p4 네블라 — 셋업 완료, p1 차례 */
    private GameState game() {
        GameState state = GameSetup.create(data, 3L, List.of(
                new GameSetup.PlayerSeat("p1", "LANTIDS"),
                new GameSetup.PlayerSeat("p2", "GLEENS"),
                new GameSetup.PlayerSeat("p3", "TERRANS"),
                new GameSetup.PlayerSeat("p4", "NEVLAS")));
        completeSetup(engine, data, state);
        state.setActivePlayer("p1");
        return state;
    }

    private String freeHex(GameState state) {
        return findHex(state, h -> !h.hasBuilding() && h.getSatelliteOwners().isEmpty()
                && h.getShip() == null && !"EMPTY".equals(h.getPlanet()));
    }

    /** owner의 광산이 planet 행성에 있다 */
    private void realMine(GameState state, String owner, String planet) {
        var hex = state.getHexes().get(freeHex(state));
        hex.setPlanet(planet);
        hex.setBuildingOwner(owner);
        hex.setBuildingType("MINE");
    }

    /** p2가 개척한 planet 행성에 p1(란티다)의 기생 광산이 얹혀 있다 */
    private void parasiteMine(GameState state, String planet) {
        var hex = state.getHexes().get(freeHex(state));
        hex.setPlanet(planet);
        hex.setBuildingOwner("p2");
        hex.setBuildingType("MINE");
        hex.setParasiteOwner("p1");
    }

    /** 최종 점수 타일을 하나로 고정하고 플레이어별 순위 VP를 돌려준다 */
    private Map<String, Integer> finalRankVp(GameState state, String tileId) {
        state.getBoard().getFinalScoringTiles().clear();
        state.getBoard().getFinalScoringTiles().add(tileId);
        var preview = engine.finalScorePreview(state);
        Map<String, Integer> rank = new java.util.LinkedHashMap<>();
        state.getPlayers().keySet().forEach(pid -> rank.put(pid, preview.get(pid).get("rank")));
        return rank;
    }

    /** p1이 빈 부스터로 패스하고 증가한 VP 중 category 항목 */
    private int passVp(GameState state, String category) {
        PlayerState p1 = state.player("p1");
        String freeBooster = state.getBoard().getBoosterHolders().entrySet().stream()
                .filter(e -> e.getValue() == null).map(Map.Entry::getKey).findFirst().orElseThrow();
        int before = p1.getVpBreakdown().getOrDefault(category, 0);
        engine.apply(state, new GameEngine.Submit("p1", "ACTION_PASS", null, Map.of("booster", freeBooster)));
        return p1.getVpBreakdown().getOrDefault(category, 0) - before;
    }

    // ═══ 소행성 건물 수 ═══

    @Test
    void 기생_광산은_최종_점수_소행성_건물_수에_세지_않는다() {
        GameState state = game();
        parasiteMine(state, "ASTEROIDS"); // p2 소행성 광산 1 + p1 기생 1
        Map<String, Integer> rank = finalRankVp(state, "FINAL_TILE_ASTEROID");
        assertEquals(18, rank.get("p2")); // 단독 1위 (기생을 세면 p1과 공동 1위로 15)
        assertEquals(0, rank.get("p1"));  // 소행성 건물 0 → 순위 VP 없음
    }

    @Test
    void 내_소행성_광산은_최종_점수_소행성_건물_수에_센다() {
        GameState state = game();
        realMine(state, "p1", "ASTEROIDS");
        assertEquals(18, finalRankVp(state, "FINAL_TILE_ASTEROID").get("p1"));
    }

    @Test
    void 기생_광산은_소행성_구역_패스_점수_고급타일에_세지_않는다() {
        GameState state = game();
        state.player("p1").getTechTiles().add("ADV_TILE_12"); // 패스: 건물 있는 소행성당 2VP
        parasiteMine(state, "ASTEROIDS");
        assertEquals(0, passVp(state, "TECH_ADV"));
    }

    @Test
    void 내_소행성_광산은_소행성_구역_패스_점수에_센다() {
        GameState state = game();
        state.player("p1").getTechTiles().add("ADV_TILE_12");
        realMine(state, "p1", "ASTEROIDS");
        assertEquals(2, passVp(state, "TECH_ADV"));
    }

    // ═══ 가이아 행성 수 ═══

    @Test
    void 기생_광산은_최종_점수_가이아_행성_수에_세지_않는다() {
        GameState state = game();
        parasiteMine(state, "GAIA");
        Map<String, Integer> rank = finalRankVp(state, "FINAL_TILE_GAIA_PLANET");
        assertEquals(18, rank.get("p2"));
        assertEquals(0, rank.get("p1"));
    }

    @Test
    void 기생_광산은_고급타일6_가이아_행성당_점수에_세지_않는다() {
        GameState state = game();
        parasiteMine(state, "GAIA");
        assertEquals(0, takeAdvTile6(state));
    }

    @Test
    void 내_가이아_광산은_고급타일6_가이아_행성당_점수에_센다() {
        GameState state = game();
        realMine(state, "p1", "GAIA");
        assertEquals(2, takeAdvTile6(state));
    }

    /** 고급 기술 타일⑥(가이아 행성당 2VP, 즉시)을 획득하고 받은 TECH_ADV VP */
    private int takeAdvTile6(GameState state) {
        PlayerState p1 = state.player("p1");
        p1.getTechTiles().add("BASIC_TILE_3");
        p1.getFederationTokens().add("FED_TILE_2");
        p1.getTracks().put("SCIENCE", 4);
        state.getBoard().getAdvTechOffers().put("SCIENCE", "ADV_TILE_6");
        state.getDecisionStack().add(new com.gaiaproject.mo_gaia_project_be.engine.model.Decision(
                state.newDecisionId(), "CHOOSE_TECH_TILE", "p1", Map.of()));
        int before = p1.getVpBreakdown().getOrDefault("TECH_ADV", 0);
        engine.apply(state, new GameEngine.Submit("p1", "CHOOSE_TECH_TILE", state.topDecision().getId(),
                Map.of("position", "SCIENCE", "advanced", true, "coveredTile", "BASIC_TILE_3")));
        return p1.getVpBreakdown().getOrDefault("TECH_ADV", 0) - before;
    }

    @Test
    void 기생_광산은_가이아_트랙_5단계_보너스_가이아_행성_수에_세지_않는다() {
        GameState state = game();
        parasiteMine(state, "GAIA");
        assertEquals(4, reachGaiaLevel5(state)); // 4 + 가이아 행성 0
    }

    @Test
    void 내_가이아_광산은_가이아_트랙_5단계_보너스에_센다() {
        GameState state = game();
        realMine(state, "p1", "GAIA");
        assertEquals(5, reachGaiaLevel5(state)); // 4 + 1
    }

    /** 가이아 트랙을 5단계로 올리고 받은 TECH_BASIC VP */
    private int reachGaiaLevel5(GameState state) {
        PlayerState p1 = state.player("p1");
        p1.getTracks().put("GAIA_FORMING", 4);
        p1.setKnowledge(20);
        p1.getFederationTokens().add("FED_TILE_2");
        int before = p1.getVpBreakdown().getOrDefault("TECH_BASIC", 0);
        engine.apply(state, new GameEngine.Submit("p1", "ACTION_RESEARCH", null, Map.of("track", "GAIA_FORMING")));
        return p1.getVpBreakdown().getOrDefault("TECH_BASIC", 0) - before;
    }

    @Test
    void 기생_광산은_부스터8_패스_가이아_행성당_점수에_세지_않는다() {
        GameState state = game();
        state.player("p1").setBooster("BOOSTER_8");
        parasiteMine(state, "GAIA");
        assertEquals(0, passVp(state, "PASS_" + state.getRound()));
    }

    @Test
    void 내_가이아_광산은_부스터8_패스_점수에_센다() {
        GameState state = game();
        state.player("p1").setBooster("BOOSTER_8");
        realMine(state, "p1", "GAIA");
        assertEquals(1, passVp(state, "PASS_" + state.getRound()));
    }

    // ═══ 가이아 광산 건설 보너스 (기본 타일⑧) ═══

    private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, -1}, {-1, 1}};

    /** p1 광산 바로 옆 빈 행성 헥스를 planet 행성으로 바꿔 두고 (host가 있으면 p2 광산 건설), 기본 타일⑧ 보유 상태로 p1이 건설한다. 받은 TECH_BASIC VP */
    private int buildNextToMine(String planet, boolean hostedByP2) {
        GameState state = game();
        PlayerState p1 = state.player("p1");
        p1.getTechTiles().add("BASIC_TILE_8"); // 가이아 광산 건설마다 3VP
        p1.setCredits(50);
        p1.setOre(50);
        p1.setQic(10);
        String mineKey = findHex(state, h -> "p1".equals(h.getBuildingOwner()) && "MINE".equals(h.getBuildingType()));
        var c = com.gaiaproject.mo_gaia_project_be.engine.map.HexCoord.parse(mineKey);
        String key = null;
        for (int[] d : DIRS) {
            String n = new com.gaiaproject.mo_gaia_project_be.engine.map.HexCoord(c.q() + d[0], c.r() + d[1]).key();
            var h = state.getHexes().get(n);
            if (h != null && !h.hasBuilding() && h.getSatelliteOwners().isEmpty() && h.getShip() == null) {
                key = n;
                break;
            }
        }
        var hex = state.getHexes().get(key);
        hex.setPlanet(planet);
        if (hostedByP2) {
            hex.setBuildingOwner("p2");
            hex.setBuildingType("MINE");
        }
        var target = com.gaiaproject.mo_gaia_project_be.engine.map.HexCoord.parse(key);
        int before = p1.getVpBreakdown().getOrDefault("TECH_BASIC", 0);
        engine.apply(state, new GameEngine.Submit("p1", "ACTION_BUILD_MINE", null,
                Map.of("hexQ", target.q(), "hexR", target.r(), "qicForRange", 0)));
        return p1.getVpBreakdown().getOrDefault("TECH_BASIC", 0) - before;
    }

    @Test
    void 기생_광산은_기본타일8_가이아_광산_건설_점수를_주지_않는다() {
        assertEquals(0, buildNextToMine("GAIA", true));
    }

    @Test
    void 내_가이아_광산_건설은_기본타일8_점수를_준다() {
        assertEquals(3, buildNextToMine("GAIA", false));
    }
}
