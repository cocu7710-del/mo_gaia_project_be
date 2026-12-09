package com.gaiaproject.mo_gaia_project_be.engine;

import com.gaiaproject.mo_gaia_project_be.engine.map.HexCoord;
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

/** 구역(섹터) 판정 — SECTOR_·DEEP_SECTOR_ 타일만 구역, 1칸 타일(SINGLE_*)은 구역이 아니다 (새 섹터 진입 3점) */
class GameSectorRuleTest {

    static GameData data;
    static GameEngine engine;

    private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, -1}, {-1, 1}};

    @BeforeAll
    static void load() {
        data = GameData.load();
        engine = new GameEngine(data);
    }

    /** p1 란티다(홈 TERRA), 현재 라운드 점수 타일 = 새 섹터 진입 3VP */
    private GameState newSectorGame() {
        GameState state = GameSetup.create(data, 3L, List.of(
                new GameSetup.PlayerSeat("p1", "LANTIDS"),
                new GameSetup.PlayerSeat("p2", "GLEENS"),
                new GameSetup.PlayerSeat("p3", "TERRANS"),
                new GameSetup.PlayerSeat("p4", "NEVLAS")));
        completeSetup(engine, data, state);
        state.getBoard().getRoundScoringTiles().set(state.getRound() - 1, "ROUND_TILE_NEW_SECTOR");
        PlayerState p1 = state.player("p1");
        p1.setCredits(50);
        p1.setOre(50);
        state.setActivePlayer("p1");
        return state;
    }

    private String adjacentFreeHex(GameState state, String key) {
        HexCoord c = HexCoord.parse(key);
        for (int[] d : DIRS) {
            String n = new HexCoord(c.q() + d[0], c.r() + d[1]).key();
            HexState h = state.getHexes().get(n);
            if (h != null && !h.hasBuilding() && h.getSatelliteOwners().isEmpty() && h.getShip() == null) {
                return n;
            }
        }
        throw new IllegalStateException("인접 빈 헥스 없음: " + key);
    }

    private int roundVp(GameState state) {
        return state.player("p1").getVpBreakdown().getOrDefault("ROUND_" + state.getRound(), 0);
    }

    /** p1 광산 옆 홈 행성(TERRA) 헥스를 sectorId로 바꿔 두고 광산 건설 — 받은 새 섹터 점수를 돌려준다 */
    private int buildMineIn(String sectorId, boolean parasite) {
        GameState state = newSectorGame();
        String p1Mine = findHex(state, h -> "p1".equals(h.getBuildingOwner()) && "MINE".equals(h.getBuildingType()));
        String key = adjacentFreeHex(state, p1Mine);
        HexState hex = state.getHexes().get(key);
        hex.setPlanet("TERRA");
        hex.setSectorId(sectorId);
        if (parasite) {
            hex.setBuildingOwner("p2");
            hex.setBuildingType("MINE");
        }
        int before = roundVp(state);
        HexCoord target = HexCoord.parse(key);
        engine.apply(state, new GameEngine.Submit("p1", "ACTION_BUILD_MINE", null,
                Map.of("hexQ", target.q(), "hexR", target.r(), "qicForRange", 0)));
        return roundVp(state) - before;
    }

    @Test
    void 기본_구역에_처음_건설하면_새_섹터_3점() {
        assertEquals(3, buildMineIn("SECTOR_TEST", false));
    }

    @Test
    void 깊은_구역에_처음_건설하면_새_섹터_3점() {
        assertEquals(3, buildMineIn("DEEP_SECTOR_TEST", false));
    }

    @Test
    void 소행성_1칸_타일은_구역이_아니라_새_섹터_점수가_없다() {
        assertEquals(0, buildMineIn("SINGLE_ASTEROIDS_1", false));
    }

    @Test
    void 초월_차원_1칸_타일은_구역이_아니라_새_섹터_점수가_없다() {
        assertEquals(0, buildMineIn("SINGLE_TRANSCENDENT_1", false));
    }

    @Test
    void 란티다_기생_광산도_아직_안_들어간_구역이면_새_섹터_3점() {
        assertEquals(3, buildMineIn("SECTOR_TEST", true));
    }

    @Test
    void 란티다_기생_광산이어도_1칸_타일은_새_섹터_점수가_없다() {
        assertEquals(0, buildMineIn("SINGLE_ASTEROIDS_1", true));
    }
}
