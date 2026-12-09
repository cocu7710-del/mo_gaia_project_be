package com.gaiaproject.mo_gaia_project_be.engine;

import com.gaiaproject.mo_gaia_project_be.engine.map.HexCoord;
import com.gaiaproject.mo_gaia_project_be.engine.model.Decision;
import com.gaiaproject.mo_gaia_project_be.engine.model.GameState;
import com.gaiaproject.mo_gaia_project_be.engine.model.HexState;
import com.gaiaproject.mo_gaia_project_be.engine.model.PlayerState;
import com.gaiaproject.mo_gaia_project_be.engine.rules.GameData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static com.gaiaproject.mo_gaia_project_be.engine.EngineTestSupport.completeSetup;
import static com.gaiaproject.mo_gaia_project_be.engine.EngineTestSupport.findHex;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 종족 심화: 브레인스톤 / 하이브 연방 / 프리 액션 / 특수 액션 / 아이타 가이아 페이즈 */
class GameFactionDepthTest {

    static GameData data;
    static GameEngine engine;

    @BeforeAll
    static void load() {
        data = GameData.load();
        engine = new GameEngine(data);
    }

    /** p1 기오덴, p2 타클론, p3 하이브, p4 아이타 */
    private GameState depthGame() {
        GameState state = GameSetup.create(data, 7L, List.of(
                new GameSetup.PlayerSeat("p1", "GEODENS"),
                new GameSetup.PlayerSeat("p2", "TAKLONS"),
                new GameSetup.PlayerSeat("p3", "IVITS"),
                new GameSetup.PlayerSeat("p4", "ITARS")));
        completeSetup(engine, data, state);
        return state;
    }

    // ═══ 브레인스톤 ═══

    @Test
    void 브레인스톤은_충전_시_우선_이동한다() {
        PlayerState p = new PlayerState();
        p.setBrainstone("BOWL1");
        p.setBowl1(2);
        GameEngine.chargePower(p, 1);
        assertEquals("BOWL2", p.getBrainstone());
        assertEquals(2, p.getBowl1()); // 일반 토큰은 그대로

        GameEngine.chargePower(p, 3); // 토큰 2개 I→II, 그다음 브레인스톤 II→III
        assertEquals("BOWL3", p.getBrainstone());
        assertEquals(0, p.getBowl1());
        assertEquals(2, p.getBowl2());
    }

    @Test
    void 브레인스톤은_3파워_가치로_사용된다() {
        PlayerState p = new PlayerState();
        p.setBrainstone("BOWL3");
        p.setBowl3(1);
        GameEngine.spendPower(p, 4, true); // 브레인스톤 3 + 토큰 1
        assertEquals("BOWL1", p.getBrainstone());
        assertEquals(0, p.getBowl3());
        assertEquals(1, p.getBowl1());

        // 3 미만 비용에 써도 잔여분 소멸
        PlayerState q = new PlayerState();
        q.setBrainstone("BOWL3");
        GameEngine.spendPower(q, 1, true);
        assertEquals("BOWL1", q.getBrainstone());
        assertEquals(0, q.getBowl1()); // 거스름 없음
    }

    @Test
    void 타클론_1파워_1크레딧_교환은_브레인스톤을_쓸_수_없다() {
        GameState state = depthGame();
        state.setActivePlayer("p2");
        PlayerState p2 = state.player("p2");
        p2.setBrainstone("BOWL3");

        EngineException ex = assertThrows(EngineException.class, () -> engine.apply(state,
                new GameEngine.Submit("p2", "ACTION_FREE", null,
                        Map.of("conversions", List.of(Map.of("conversion", "PW1_CREDIT", "useBrainstone", true))))));
        assertTrue(ex.getMessage().contains("브레인스톤"));
        assertEquals("BOWL3", p2.getBrainstone()); // 거부됐으니 그대로
    }

    @Test
    void 타클론_전용_교환은_브레인스톤_3파워로_크레딧_3을_준다() {
        GameState state = depthGame();
        state.setActivePlayer("p2");
        PlayerState p2 = state.player("p2");
        p2.setBrainstone("BOWL3");
        p2.setBowl3(0);
        int creditsBefore = p2.getCredits();

        engine.apply(state, new GameEngine.Submit("p2", "ACTION_FREE", null,
                Map.of("conversions", List.of(Map.of("conversion", "TAKLONS_BRAINSTONE_CREDIT3", "useBrainstone", true)))));

        assertEquals("BOWL1", p2.getBrainstone());
        assertEquals(creditsBefore + 3, p2.getCredits());
    }

    @Test
    void 타클론_표준_파워3_광석_교환도_브레인스톤을_쓸_수_없다() {
        GameState state = depthGame();
        state.setActivePlayer("p2");
        PlayerState p2 = state.player("p2");
        p2.setBrainstone("BOWL3");

        EngineException ex = assertThrows(EngineException.class, () -> engine.apply(state,
                new GameEngine.Submit("p2", "ACTION_FREE", null,
                        Map.of("conversions", List.of(Map.of("conversion", "PW3_ORE", "useBrainstone", true))))));
        assertTrue(ex.getMessage().contains("브레인스톤"));
        assertEquals("BOWL3", p2.getBrainstone());
    }

    @Test
    void 타클론_전용_교환은_브레인스톤_단독으로_광석1을_낭비_없이_준다() {
        GameState state = depthGame();
        state.setActivePlayer("p2");
        PlayerState p2 = state.player("p2");
        p2.setBrainstone("BOWL3");
        p2.setBowl3(3); // 일반 토큰은 그대로 남아야 함 — 브레인스톤만 소모
        int oreBefore = p2.getOre();

        engine.apply(state, new GameEngine.Submit("p2", "ACTION_FREE", null,
                Map.of("conversions", List.of(Map.of("conversion", "TAKLONS_BRAINSTONE_ORE1", "useBrainstone", true)))));

        assertEquals("BOWL1", p2.getBrainstone());
        assertEquals(3, p2.getBowl3()); // 낭비 없음 — 일반 토큰 소모 없음
        assertEquals(oreBefore + 1, p2.getOre());
    }

    @Test
    void 타클론_전용_교환은_브레인스톤과_일반_토큰_1개로_지식1을_준다() {
        GameState state = depthGame();
        state.setActivePlayer("p2");
        PlayerState p2 = state.player("p2");
        p2.setBrainstone("BOWL3");
        p2.setBowl3(1);
        int knowledgeBefore = p2.getKnowledge();

        engine.apply(state, new GameEngine.Submit("p2", "ACTION_FREE", null,
                Map.of("conversions", List.of(Map.of("conversion", "TAKLONS_BRAINSTONE_KNOWLEDGE1", "useBrainstone", true)))));

        assertEquals("BOWL1", p2.getBrainstone());
        assertEquals(0, p2.getBowl3()); // 일반 토큰 1개도 함께 소모(브레인스톤3+토큰1=4)
        assertEquals(knowledgeBefore + 1, p2.getKnowledge());
    }

    @Test
    void 배치_내_소각은_제출_순서와_무관하게_먼저_처리돼_브레인스톤_지름길_이후_바로_사용할_수_있다() {
        GameState state = depthGame();
        state.setActivePlayer("p2");
        PlayerState p2 = state.player("p2");
        p2.setBrainstone("BOWL2");
        p2.setBowl2(1); // 브레인스톤 지름길: 일반 토큰 1개만 소모하고 브레인스톤이 Ⅲ구역으로 이동
        p2.setBowl3(0);
        int oreBefore = p2.getOre();

        // 제출 순서상 브레인스톤 교환이 먼저지만, 엔진은 소각을 먼저 처리해야 성공한다
        engine.apply(state, new GameEngine.Submit("p2", "ACTION_FREE", null,
                Map.of("conversions", List.of(
                        Map.of("conversion", "TAKLONS_BRAINSTONE_ORE1", "useBrainstone", true),
                        Map.of("conversion", "BURN")))));

        assertEquals("BOWL1", p2.getBrainstone()); // 사용 후 Ⅰ구역 복귀
        assertEquals(0, p2.getBowl2());
        assertEquals(0, p2.getBowl3());
        assertEquals(oreBefore + 1, p2.getOre());
    }

    @Test
    void 타클론_PI는_리치_수락_시_토큰을_추가로_받고_1파워도_수동이다() {
        GameState state = depthGame();
        // p2(타클론)에 PI 배치
        String piKey = findHex(state, h -> !h.hasBuilding() && !"EMPTY".equals(h.getPlanet()));
        state.getHexes().get(piKey).setBuildingOwner("p2");
        state.getHexes().get(piKey).setBuildingType("PLANETARY_INSTITUTE");

        // p1이 그 옆에 광산 건설 → 리치 발생
        PlayerState p1 = state.player("p1");
        p1.setCredits(50);
        p1.setOre(50);
        p1.setQic(50);
        // PI에서 거리 2 이내의 건설 가능 행성 찾기
        String targetKey = state.getHexes().entrySet().stream()
                .filter(e -> {
                    HexState h = e.getValue();
                    return !h.hasBuilding() && !"EMPTY".equals(h.getPlanet()) && !"GAIA".equals(h.getPlanet())
                            && !"TRANSDIM".equals(h.getPlanet()) && !"ASTEROIDS".equals(h.getPlanet())
                            && HexCoord.parse(e.getKey()).distance(HexCoord.parse(piKey)) <= 2;
                })
                .map(Map.Entry::getKey).findFirst().orElseThrow();
        HexCoord target = HexCoord.parse(targetKey);
        int qic = EngineTestSupport.qicForRange(state, "p1", target, 1);
        engine.apply(state, new GameEngine.Submit("p1", "ACTION_BUILD_MINE", null,
                Map.of("hexQ", target.q(), "hexR", target.r(), "qicForRange", qic)));

        // 타클론 PI 리치 결정 (context.taklonsPi)
        Decision leech = state.getDecisionStack().stream()
                .filter(d -> "LEECH_RESPONSE".equals(d.getType()) && "p2".equals(d.getTarget()))
                .findFirst().orElseThrow();
        assertTrue(Boolean.TRUE.equals(leech.getContext().get("taklonsPi")));

        PlayerState p2 = state.player("p2");
        int tokensBefore = p2.getBowl1() + p2.getBowl2() + p2.getBowl3();
        while (!state.getDecisionStack().isEmpty()) {
            Decision top = state.topDecision();
            engine.apply(state, new GameEngine.Submit(top.getTarget(), "LEECH_RESPONSE", top.getId(),
                    Map.of("accept", true, "order", "TOKEN_FIRST")));
        }
        assertEquals(tokensBefore + 1, p2.getBowl1() + p2.getBowl2() + p2.getBowl3()); // +1 토큰
    }

    @Test
    void 타클론_PI_리치는_토큰_먼저면_새_토큰이_충전에_같이_밀려_올라간다() {
        GameState state = depthGame();
        PlayerState p2 = state.player("p2");
        p2.setBowl1(0);
        p2.setBrainstone("BOWL1");
        p2.setBowl2(2);
        p2.setBowl3(1);

        Decision leech = new Decision(state.newDecisionId(), "LEECH_RESPONSE", "p2",
                Map.of("from", "p1", "amount", 2, "vpCost", 1, "taklonsPi", true));
        state.getDecisionStack().add(leech);
        engine.apply(state, new GameEngine.Submit("p2", "LEECH_RESPONSE", leech.getId(),
                Map.of("accept", true, "order", "TOKEN_FIRST")));

        // 새 토큰이 Ⅰ구역에 먼저 들어간 뒤 2회 충전 — 브레인스톤이 Ⅱ구역으로, 새 토큰이 그 자리를 밀어 Ⅱ→Ⅲ 채움
        assertEquals("BOWL2", p2.getBrainstone());
        assertEquals(0, p2.getBowl1());
        assertEquals(3, p2.getBowl2());
        assertEquals(1, p2.getBowl3());
    }

    @Test
    void 타클론_PI_리치는_충전_먼저면_새_토큰이_Ⅰ구역에_남고_브레인스톤만_더_이동한다() {
        GameState state = depthGame();
        PlayerState p2 = state.player("p2");
        p2.setBowl1(0);
        p2.setBrainstone("BOWL1");
        p2.setBowl2(2);
        p2.setBowl3(1);

        Decision leech = new Decision(state.newDecisionId(), "LEECH_RESPONSE", "p2",
                Map.of("from", "p1", "amount", 2, "vpCost", 1, "taklonsPi", true));
        state.getDecisionStack().add(leech);
        engine.apply(state, new GameEngine.Submit("p2", "LEECH_RESPONSE", leech.getId(),
                Map.of("accept", true, "order", "CHARGE_FIRST")));

        // 2회 충전이 새 토큰 없이 먼저 적용 — 브레인스톤이 Ⅰ→Ⅱ→Ⅲ까지 이동, 그 후 새 토큰이 Ⅰ구역에 남음
        assertEquals("BOWL3", p2.getBrainstone());
        assertEquals(1, p2.getBowl1());
        assertEquals(2, p2.getBowl2());
        assertEquals(1, p2.getBowl3());
    }

    // ═══ 하이브 연방 ═══

    @Test
    void 하이브는_QIC_위성으로_누적_연방을_확장한다() {
        GameState state = depthGame();
        PlayerState p3 = state.player("p3");
        p3.setQic(10);
        state.setActivePlayer("p3");

        // 1차 연방: 인접 3헥스 파워 7
        List<HexCoord> cluster = List.of(new HexCoord(0, 0), new HexCoord(1, 0), new HexCoord(0, 1));
        String[] types = {"PLANETARY_INSTITUTE", "ACADEMY", "MINE"};
        for (int i = 0; i < 3; i++) {
            HexState hex = state.getHexes().get(cluster.get(i).key());
            hex.setBuildingOwner("p3");
            hex.setBuildingType(types[i]);
        }
        engine.apply(state, new GameEngine.Submit("p3", "ACTION_FORM_FEDERATION", null,
                Map.of("buildings", cluster.stream().map(HexCoord::key).toList(), "satellites", List.of())));
        Decision tile1 = state.topDecision();
        String supplied = state.getBoard().getFederationSupply().entrySet().stream()
                .filter(e -> e.getValue() > 0).map(Map.Entry::getKey).findFirst().orElseThrow();
        engine.apply(state, new GameEngine.Submit("p3", "CHOOSE_FEDERATION_TILE", tile1.getId(), Map.of("tile", supplied)));
        assertEquals(1, p3.getFederationsFormedCount());

        // 2차: 목표 파워 14 — 기존 7 + 신규 7 (인접 확장, 위성 1개 = QIC)
        List<HexCoord> extension = List.of(new HexCoord(1, 1), new HexCoord(2, 0), new HexCoord(2, 1));
        String[] types2 = {"ACADEMY", "PLANETARY_INSTITUTE", "MINE"};
        for (int i = 0; i < 3; i++) {
            HexState hex = state.getHexes().get(extension.get(i).key());
            hex.setBuildingOwner("p3");
            hex.setBuildingType(types2[i]);
        }
        state.setTurnEndPending(false); // 자유 행동 구간 종료 처리 (테스트 편의)
        state.setActivePlayer("p3");
        int qicBefore = p3.getQic();
        engine.apply(state, new GameEngine.Submit("p3", "ACTION_FORM_FEDERATION", null,
                Map.of("buildings", extension.stream().map(HexCoord::key).toList(), "satellites", List.of())));
        assertEquals(qicBefore, p3.getQic()); // 위성 없음 → QIC 소모 없음
        assertEquals(1, p3.getFederations().size()); // 단일 그룹 유지
        Decision tile2 = state.topDecision();
        assertEquals("CHOOSE_FEDERATION_TILE", tile2.getType());
    }

    @Test
    void 하이브_2차_연방은_파워_14가_필요하다() {
        GameState state = depthGame();
        PlayerState p3 = state.player("p3");
        p3.setFederationsFormedCount(1); // 이미 1회 결성한 상태로 가정
        state.setActivePlayer("p3");

        List<HexCoord> cluster = List.of(new HexCoord(0, 0), new HexCoord(1, 0), new HexCoord(0, 1));
        String[] types = {"PLANETARY_INSTITUTE", "ACADEMY", "MINE"}; // 파워 7 < 14
        for (int i = 0; i < 3; i++) {
            HexState hex = state.getHexes().get(cluster.get(i).key());
            hex.setBuildingOwner("p3");
            hex.setBuildingType(types[i]);
        }
        assertThrows(EngineException.class, () -> engine.apply(state,
                new GameEngine.Submit("p3", "ACTION_FORM_FEDERATION", null,
                        Map.of("buildings", cluster.stream().map(HexCoord::key).toList(), "satellites", List.of()))));
    }

    // ═══ 프리 액션 / 특수 액션 ═══

    @Test
    void 프리_액션은_턴을_소모하지_않는다() {
        GameState state = depthGame();
        PlayerState p1 = state.player("p1");
        int bowl1Before = p1.getBowl1();
        int qicBefore = p1.getQic();
        p1.setBowl3(4);

        engine.apply(state, new GameEngine.Submit("p1", "ACTION_FREE", null,
                Map.of("conversions", List.of(Map.of("conversion", "PW4_QIC")))));

        assertEquals("p1", state.getActivePlayer()); // 턴 유지
        assertEquals(0, p1.getBowl3());
        assertEquals(bowl1Before + 4, p1.getBowl1()); // 사용한 파워 bowl1 복귀
        assertEquals(qicBefore + 1, p1.getQic());
    }

    @Test
    void 아이타는_소각_시_가이아_구역에_토큰이_쌓인다() {
        GameState state = depthGame();
        PlayerState p4 = state.player("p4"); // ITARS: 4/4/0
        state.setActivePlayer("p4");

        engine.apply(state, new GameEngine.Submit("p4", "ACTION_FREE", null,
                Map.of("conversions", List.of(Map.of("conversion", "BURN")))));

        assertEquals(2, p4.getBowl2()); // 4 - 2
        assertEquals(1, p4.getBowl3());
        assertEquals(1, p4.getGaiaPower()); // 소각 제거분이 가이아 구역으로
    }

    @Test
    void 기술_타일_액션은_라운드당_1회다() {
        GameState state = depthGame();
        PlayerState p1 = state.player("p1");
        p1.getTechTiles().add("BASIC_TILE_1"); // 액션: 파워 4 차징
        int bowl2Before = p1.getBowl2();

        engine.apply(state, new GameEngine.Submit("p1", "ACTION_SPECIAL", null,
                Map.of("source", "TECH_TILE", "id", "BASIC_TILE_1")));
        assertTrue(p1.getBowl2() != bowl2Before || p1.getBowl3() > 0);

        state.setActivePlayer("p1");
        assertThrows(EngineException.class, () -> engine.apply(state,
                new GameEngine.Submit("p1", "ACTION_SPECIAL", null,
                        Map.of("source", "TECH_TILE", "id", "BASIC_TILE_1"))));
    }

    @Test
    void 하이브_우주정거장은_리치_없이_배치된다() {
        GameState state = depthGame();
        PlayerState p3 = state.player("p3");
        p3.setQic(20);
        state.setActivePlayer("p3");

        // 하이브 건물(의회)에서 도달 가능한 빈 우주 찾기
        String emptyKey = findHex(state, h -> "EMPTY".equals(h.getPlanet()) && !h.hasBuilding()
                && h.getSatelliteOwners().isEmpty() && h.getShip() == null);
        HexCoord target = HexCoord.parse(emptyKey);
        int qic = EngineTestSupport.qicForRange(state, "p3", target, 1);

        engine.apply(state, new GameEngine.Submit("p3", "ACTION_SPECIAL", null,
                Map.of("source", "FACTION", "id", "PI_ACTION_SPACE_STATION",
                        "hexQ", target.q(), "hexR", target.r(), "qicForRange", qic)));

        assertEquals("SPACE_STATION", state.getHexes().get(emptyKey).getBuildingType());
        assertTrue(state.getDecisionStack().isEmpty()); // 리치 없음 ✅확정
    }

    @Test
    void 하이브_우주정거장은_깊은_구역_섹터_건물_수에_포함되지_않는다() {
        GameState state = depthGame();
        PlayerState p3 = state.player("p3");
        p3.setQic(20);
        p3.getTechTiles().add("ADV_TILE_11"); // 패스: 깊은 구역 섹터당 2vp
        state.setActivePlayer("p3");

        String emptyKey = findHex(state, h -> "EMPTY".equals(h.getPlanet()) && !h.hasBuilding()
                && h.getSatelliteOwners().isEmpty() && h.getShip() == null
                && h.getSectorId() != null && h.getSectorId().startsWith("DEEP_"));
        HexCoord target = HexCoord.parse(emptyKey);
        int qic = EngineTestSupport.qicForRange(state, "p3", target, 1);

        engine.apply(state, new GameEngine.Submit("p3", "ACTION_SPECIAL", null,
                Map.of("source", "FACTION", "id", "PI_ACTION_SPACE_STATION",
                        "hexQ", target.q(), "hexR", target.r(), "qicForRange", qic)));
        assertEquals("SPACE_STATION", state.getHexes().get(emptyKey).getBuildingType());

        state.setActivePlayer("p3");
        state.setTurnEndPending(false); // 우주정거장 배치가 이번 턴의 메인 액션이었던 것을 테스트 편의상 되돌림
        int vpBefore = p3.getVp();
        String freeBooster = state.getBoard().getBoosterHolders().entrySet().stream()
                .filter(e -> e.getValue() == null).map(Map.Entry::getKey).findFirst().orElseThrow();
        engine.apply(state, new GameEngine.Submit("p3", "ACTION_PASS", null, Map.of("booster", freeBooster)));
        // 우주정거장만 있을 뿐 실제 건물이 없으므로 깊은 구역 보너스(2vp)가 발동하지 않아야 한다
        assertEquals(vpBefore, p3.getVp());
    }

    // ═══ 아이타 가이아 페이즈 ═══

    @Test
    void 아이타는_라운드_경계에_가이아_파워_4개로_기술_타일을_얻는다() {
        GameState state = depthGame();
        PlayerState p4 = state.player("p4");
        // PI 배치 + 가이아 구역 5토큰
        String piKey = findHex(state, h -> !h.hasBuilding() && !"EMPTY".equals(h.getPlanet()));
        state.getHexes().get(piKey).setBuildingOwner("p4");
        state.getHexes().get(piKey).setBuildingType("PLANETARY_INSTITUTE");
        p4.setGaiaPower(5);

        // 전원 패스 → 라운드 경계
        for (int i = 0; i < 4; i++) {
            String player = state.getActivePlayer();
            String freeBooster = state.getBoard().getBoosterHolders().entrySet().stream()
                    .filter(e -> e.getValue() == null).map(Map.Entry::getKey).findFirst().orElseThrow();
            engine.apply(state, new GameEngine.Submit(player, "ACTION_PASS", null, Map.of("booster", freeBooster)));
        }

        // 스택 순서대로 해소: 수입 파워 순서 → 아이타 희생 선택 → 기술 타일 선택
        boolean sacrificed = false;
        boolean tilePicked = false;
        while (!state.getDecisionStack().isEmpty()) {
            Decision top = state.topDecision();
            switch (top.getType()) {
                case "INCOME_POWER_ORDER" -> engine.apply(state, new GameEngine.Submit(
                        top.getTarget(), "INCOME_POWER_ORDER", top.getId(), Map.of("order", "TOKENS_FIRST")));
                case "ITARS_GAIA_TECH" -> {
                    int bowl1Before = p4.getBowl1();
                    engine.apply(state, new GameEngine.Submit("p4", "ITARS_GAIA_TECH", top.getId(),
                            Map.of("sacrificeCount", 1)));
                    // 잔여분(5-4=1)은 타일 선택 전에 bowl1 복귀 → 타일 획득 차징에 사용 가능
                    assertEquals(bowl1Before + 1, p4.getBowl1());
                    sacrificed = true;
                }
                case "CHOOSE_TECH_TILE" -> {
                    engine.apply(state, new GameEngine.Submit(top.getTarget(), "CHOOSE_TECH_TILE", top.getId(),
                            Map.of("position", "AI")));
                    tilePicked = true;
                }
                default -> throw new IllegalStateException("예상 밖 결정: " + top.getType());
            }
        }
        assertTrue(sacrificed);
        assertTrue(tilePicked);
        assertEquals(1, p4.getTechTiles().size());
    }

    // ═══ 최종 점수 "위성" 지표 — 하이브 우주정거장 포함 (기물 기준) ═══

    /** 최종 점수 타일을 FINAL_TILE_SATELLITES 하나로 고정하고 플레이어별 순위 VP를 돌려준다 */
    private Map<String, Integer> satelliteRankVp(GameState state) {
        state.getBoard().getFinalScoringTiles().clear();
        state.getBoard().getFinalScoringTiles().add("FINAL_TILE_SATELLITES");
        var preview = engine.finalScorePreview(state);
        Map<String, Integer> rank = new java.util.LinkedHashMap<>();
        state.getPlayers().keySet().forEach(pid -> rank.put(pid, preview.get(pid).get("rank")));
        return rank;
    }

    /** 위성·건물·함대가 없는 빈 우주 헥스 n개 */
    private List<String> freeSpaceKeys(GameState state, int n) {
        return state.getHexes().entrySet().stream()
                .filter(e -> "EMPTY".equals(e.getValue().getPlanet()) && !e.getValue().hasBuilding()
                        && e.getValue().getSatelliteOwners().isEmpty() && e.getValue().getShip() == null)
                .map(Map.Entry::getKey).limit(n).toList();
    }

    private void putStation(GameState state, String key, String owner) {
        state.getHexes().get(key).setBuildingOwner(owner);
        state.getHexes().get(key).setBuildingType("SPACE_STATION");
    }

    @Test
    void 위성_지표는_정거장만_가진_하이브도_센다() {
        GameState state = depthGame();
        List<String> keys = freeSpaceKeys(state, 3);
        keys.subList(0, 2).forEach(k -> state.getHexes().get(k).getSatelliteOwners().add("p1")); // 기오덴 위성 2
        putStation(state, keys.get(2), "p3"); // 하이브 정거장 1

        Map<String, Integer> rank = satelliteRankVp(state);
        assertEquals(18, rank.get("p1"));
        assertEquals(12, rank.get("p3")); // 정거장 1 → 2위 (0이면 순위 VP 없음)
    }

    @Test
    void 위성_지표는_하이브_QIC_위성과_정거장을_합산한다() {
        GameState state = depthGame();
        List<String> keys = freeSpaceKeys(state, 5);
        keys.subList(0, 3).forEach(k -> state.getHexes().get(k).getSatelliteOwners().add("p1")); // 기오덴 3
        state.getHexes().get(keys.get(3)).getSatelliteOwners().add("p3"); // 하이브 위성 1
        putStation(state, keys.get(4), "p3"); // + 정거장 1 = 2 (정거장 무시 시 1)

        // p3 = 2, p1 = 3 → p1 1위, p3 2위. 같은 값이 되도록 p1을 2로 줄이면 공동 순위
        assertEquals(12, satelliteRankVp(state).get("p3"));
        state.getHexes().get(keys.get(2)).getSatelliteOwners().remove("p1");
        Map<String, Integer> tie = satelliteRankVp(state);
        assertEquals(15, tie.get("p1")); // 2 = 2 동률 → (18+12)/2
        assertEquals(15, tie.get("p3"));
    }

    @Test
    void 위성_지표는_일반_종족의_기존_값을_유지한다() {
        GameState state = depthGame();
        List<String> keys = freeSpaceKeys(state, 3);
        keys.subList(0, 2).forEach(k -> state.getHexes().get(k).getSatelliteOwners().add("p1"));
        state.getHexes().get(keys.get(2)).getSatelliteOwners().add("p2");

        Map<String, Integer> rank = satelliteRankVp(state);
        assertEquals(18, rank.get("p1"));
        assertEquals(12, rank.get("p2"));
        assertEquals(0, rank.get("p3"));
        assertEquals(0, rank.get("p4"));
    }


    // ═══ 하이브 정거장·위성 겹침 — 내 기물끼리는 불가, 남의 기물과는 가능 ═══

    private GameEngine.Submit stationSubmit(GameState state, String key) {
        HexCoord target = HexCoord.parse(key);
        int qic = EngineTestSupport.qicForRange(state, "p3", target, 1);
        return new GameEngine.Submit("p3", "ACTION_SPECIAL", null,
                Map.of("source", "FACTION", "id", "PI_ACTION_SPACE_STATION",
                        "hexQ", target.q(), "hexR", target.r(), "qicForRange", qic));
    }

    /** 정거장 배치 가능한 빈 우주 헥스 + 그 위에 satelliteOwner의 위성을 올려 둔 상태 */
    private String hexWithSatelliteOf(GameState state, String satelliteOwner) {
        state.player("p3").setQic(20);
        state.setActivePlayer("p3");
        String key = findHex(state, h -> "EMPTY".equals(h.getPlanet()) && !h.hasBuilding()
                && h.getSatelliteOwners().isEmpty() && h.getShip() == null);
        state.getHexes().get(key).getSatelliteOwners().add(satelliteOwner);
        return key;
    }

    @Test
    void 하이브는_내_위성이_있는_헥스에_정거장을_놓을_수_없다() {
        GameState state = depthGame();
        String key = hexWithSatelliteOf(state, "p3");

        EngineException e = assertThrows(EngineException.class,
                () -> engine.apply(state, stationSubmit(state, key)));
        assertTrue(e.getMessage().contains("위성"), e.getMessage());
        assertEquals(null, state.getHexes().get(key).getBuildingType());
    }

    @Test
    void 하이브는_남의_위성이_있는_헥스에는_정거장을_놓을_수_있다() {
        GameState state = depthGame();
        String key = hexWithSatelliteOf(state, "p1");

        engine.apply(state, stationSubmit(state, key));
        assertEquals("SPACE_STATION", state.getHexes().get(key).getBuildingType());
        assertEquals("p3", state.getHexes().get(key).getBuildingOwner());
        assertTrue(state.getHexes().get(key).getSatelliteOwners().contains("p1"));
    }

    /** 파워 7 클러스터 (0,0)PI·(2,0)연구소·(4,0)교역소 — 위성 (1,0)·(3,0)으로 연결. (3,0)에 stationOwner의 정거장 */
    private GameEngine.Submit federationOverStation(GameState state, String stationOwner) {
        PlayerState p3 = state.player("p3");
        p3.setQic(10);
        state.setActivePlayer("p3");
        String[][] buildings = {{"0,0", "PLANETARY_INSTITUTE"}, {"2,0", "RESEARCH_LAB"}, {"4,0", "TRADING_STATION"}};
        for (String[] spec : buildings) {
            HexState hex = state.getHexes().get(spec[0]);
            hex.setBuildingOwner("p3");
            hex.setBuildingType(spec[1]);
        }
        for (String key : List.of("1,0", "3,0")) {
            HexState hex = state.getHexes().get(key);
            hex.setPlanet("EMPTY");
            hex.setBuildingOwner(null);
            hex.setBuildingType(null);
            hex.setShip(null);
        }
        putStationAt(state, "3,0", stationOwner);
        return new GameEngine.Submit("p3", "ACTION_FORM_FEDERATION", null,
                Map.of("buildings", List.of("0,0", "2,0", "4,0"), "satellites", List.of("1,0", "3,0")));
    }

    private void putStationAt(GameState state, String key, String owner) {
        state.getHexes().get(key).setBuildingOwner(owner);
        state.getHexes().get(key).setBuildingType("SPACE_STATION");
    }

    @Test
    void 하이브는_내_정거장이_있는_헥스에_위성을_놓을_수_없다() {
        GameState state = depthGame();
        GameEngine.Submit submit = federationOverStation(state, "p3");

        EngineException e = assertThrows(EngineException.class, () -> engine.apply(state, submit));
        assertTrue(e.getMessage().contains("3,0"), e.getMessage());
        assertTrue(state.getHexes().get("3,0").getSatelliteOwners().isEmpty());
    }

    @Test
    void 하이브는_남의_정거장이_있는_헥스에는_위성을_놓을_수_있다() {
        GameState state = depthGame();
        GameEngine.Submit submit = federationOverStation(state, "p1"); // 다른 플레이어 소유 정거장 (테스트 편의 직접 배치)

        engine.apply(state, submit);
        assertTrue(state.getHexes().get("3,0").getSatelliteOwners().contains("p3"));
    }
}
