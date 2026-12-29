package dev.letsgoaway.geyserextras.spigot.regions;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.geysermc.geyser.session.GeyserSession;
import org.geysermc.geyser.session.cache.PreferencesCache;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RegionHudTest {
    @Test
    void showsOnlyOutsideHomeAndClearsOnceOnReturnOrWhenHidden() {
        var session = mock(GeyserSession.class);
        var preferences = mock(PreferencesCache.class);
        when(session.getPreferencesCache()).thenReturn(preferences);
        when(session.isSpawned()).thenReturn(true);
        when(session.locale()).thenReturn("zh_CN");
        when(preferences.isAllowShowCoordinates()).thenReturn(true);
        when(preferences.isPrefersShowCoordinates()).thenReturn(true);
        var hud = new RegionHud(session);
        var next = new Region(32, -32);
        hud.update(Region.HOME, 0, 65, 0);
        verify(session, never()).sendJsonUIData(anyString(), anyString());
        hud.update(next, 17, 65, -20);
        hud.update(next, 17, 65, -20);
        verify(session).sendJsonUIData("gp_coords", "\u670d\u52a1\u7aef: 17, 65, -20");
        hud.update(Region.HOME, 0, 65, 0);
        hud.update(Region.HOME, 1, 65, 1);
        verify(session).sendJsonUIData("gp_coords", "");
        hud.update(next, 16, 65, -17);
        when(session.isReducedDebugInfo()).thenReturn(true);
        hud.update(next, 16, 65, -17);
        when(session.isReducedDebugInfo()).thenReturn(false);
        when(preferences.isPrefersShowCoordinates()).thenReturn(false);
        hud.update(next, 16, 65, -17);
        when(preferences.isPrefersShowCoordinates()).thenReturn(true);
        when(preferences.isAllowShowCoordinates()).thenReturn(false);
        hud.update(next, 16, 65, -17);
        verify(session, times(2)).sendJsonUIData("gp_coords", "");
        verify(session, times(4)).sendJsonUIData(anyString(), anyString());
    }

    @Test
    void restoresStationaryCoordinatesOnceAfterCooldownButNeverInHomeRegion() {
        var session = mock(GeyserSession.class);
        var preferences = mock(PreferencesCache.class);
        when(session.getPreferencesCache()).thenReturn(preferences);
        when(session.isSpawned()).thenReturn(true);
        when(session.locale()).thenReturn("en_US");
        when(preferences.isAllowShowCoordinates()).thenReturn(true);
        when(preferences.isPrefersShowCoordinates()).thenReturn(true);
        var hud = new RegionHud(session);
        var outside = new Region(32768, -32768);
        when(session.isNeedAttackCooldownClear()).thenReturn(false, true, true, false, false, true);
        for (int i = 0; i < 6; i++) hud.update(outside, 16520, 71, -16511);
        verify(session, times(2)).sendJsonUIData("gp_coords", "Server: 16520, 71, -16511");
        hud.update(Region.HOME, 1, 71, 1);
        when(session.isNeedAttackCooldownClear()).thenReturn(false);
        hud.update(Region.HOME, 1, 71, 1);
        verify(session).sendJsonUIData("gp_coords", "");
        verify(session, times(3)).sendJsonUIData(anyString(), anyString());
    }

    @Test
    void embeddedPackTargetsVanillaCoordinateSlotAndMatchesDataKey() throws IOException {
        var mapper = new ObjectMapper();
        boolean hud = false, manifest = false;
        try (var zip = new ZipInputStream(getClass().getResourceAsStream("/GeyserPlusRegions.mcpack"))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                if (entry.getName().equals("manifest.json")) {
                    assertEquals("resources", mapper.readTree(zip.readAllBytes()).at("/modules/0/type").asText());
                    manifest = true;
                } else if (entry.getName().equals("ui/hud_screen.json")) {
                    var json = mapper.readTree(zip.readAllBytes());
                    var mod = json.path("root_panel/chat_stack").at("/modifications/0");
                    assertEquals("player_position", mod.path("control_name").asText());
                    assertEquals("insert_after", mod.path("operation").asText());
                    var prefix = "geyseropt:" + RegionHud.KEY + ":";
                    assertEquals(prefix, json.at("/gp_region_data/$gp_prefix").asText());
                    assertEquals(prefix, json.at("/gp_region_line/$gp_prefix").asText());
                    String format = "'%." + prefix.length() + "s'";
                    assertTrue(json.at("/gp_region_data/bindings/2/source_property_name").asText().contains(format));
                    var gate = json.at("/gp_region_line/bindings/3");
                    assertEquals("#visible", gate.path("target_property_name").asText());
                    String condition = gate.path("source_property_name").asText();
                    assertTrue(condition.contains("((" + format + " * #gp_line) = $gp_prefix)"));
                    assertTrue(condition.contains("not (#gp_line = $gp_prefix)"));
                    var label = json.at("/gp_region_line/controls/0/gp_region_label/bindings/0");
                    assertEquals("gp_region_line", label.path("source_control_name").asText());
                    assertEquals("(#gp_line - $gp_prefix)", label.path("source_property_name").asText());
                    hud = true;
                }
            }
        }
        assertTrue(hud && manifest);
    }
}
