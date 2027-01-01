package dev.letsgoaway.geyserextras.core.menus.settings.sections;

import dev.letsgoaway.geyserextras.core.version.PluginVersion;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CreditsSectionTest {
    @Test
    void localizesCreditsWithoutDownloadingTheUpstreamFile() {
        String chinese = CreditsSection.credits("zh_CN");
        String english = CreditsSection.credits("en_US");
        assertEquals(chinese, CreditsSection.credits("ZH-tw"));
        assertEquals(english, CreditsSection.credits("fr_FR"));
        assertTrue(chinese.contains("项目维护：leemwood"));
        assertTrue(english.contains("Maintainer: leemwood"));
        assertTrue(chinese.contains("官方文档\nhttps://lemwood.miawa.cn/docs/category/geyserplus"));
        assertTrue(english.contains("Official documentation\nhttps://lemwood.miawa.cn/en/docs/category/geyserplus"));
        for (String text : new String[]{chinese, english}) {
            assertTrue(text.contains("GeyserPlus " + PluginVersion.GE_VERSION));
            assertTrue(text.contains("https://github.com/leemwood/GeyserPlus/issues"));
            assertTrue(text.contains("LetsGoAway"));
            assertTrue(text.contains("onechris"));
            assertTrue(text.contains("柠枺 (NingMo)"));
        }
    }
}
