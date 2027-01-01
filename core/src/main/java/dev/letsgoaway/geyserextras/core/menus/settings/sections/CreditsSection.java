package dev.letsgoaway.geyserextras.core.menus.settings.sections;

import dev.letsgoaway.geyserextras.core.ExtrasPlayer;
import dev.letsgoaway.geyserextras.core.form.BedrockForm;
import dev.letsgoaway.geyserextras.core.form.elements.Label;
import dev.letsgoaway.geyserextras.core.locale.BedrockLocale;
import dev.letsgoaway.geyserextras.core.version.PluginVersion;
import org.geysermc.cumulus.util.FormImage;
import org.geysermc.geyser.session.GeyserSession;

import java.util.List;

import static dev.letsgoaway.geyserextras.core.GeyserExtras.DOCS_EN;
import static dev.letsgoaway.geyserextras.core.GeyserExtras.DOCS_ZH;

public class CreditsSection extends Section {
    private static final String PROJECT = "https://github.com/leemwood/GeyserPlus";

    @Override
    public void build(BedrockForm menu, GeyserSession session, ExtrasPlayer player) {
        menu.add(new Label(credits(session.locale())));
    }

    static String credits(String locale) {
        boolean zh = locale.regionMatches(true, 0, "zh", 0, 2);
        return String.join("\n",
                "§6§lGeyserPlus " + PluginVersion.GE_VERSION + "§r",
                zh ? "项目维护：leemwood" : "Maintainer: leemwood",
                zh ? "GeyserExtras 原作者：LetsGoAway" : "Original GeyserExtras author: LetsGoAway",
                zh ? "实验功能：基岩版大坐标精度修复（界域）" : "Experimental: Bedrock coordinate precision (regions)",
                "",
                zh ? "§b§l项目与反馈§r" : "§b§lProject and feedback§r",
                zh ? "官方文档" : "Official documentation",
                zh ? DOCS_ZH : DOCS_EN,
                PROJECT, PROJECT + "/issues",
                zh ? "QQ 交流群：964498276" : "QQ group: 964498276",
                "",
                zh ? "§6§l原项目贡献者§r" : "§6§lGeyserExtras contributors§r",
                "onechris, Clumsius Pavillion (clumsius), TankObliterator (tankobliterator)",
                zh ? "感谢 GeyserMC 团队和社区的支持。" : "Thanks to the GeyserMC team and community.",
                "",
                zh ? "§a§l翻译§r" : "§a§lTranslators§r",
                "en: LetsGoAway", "zh_TW: Vincent Wang (vincentx0905)", "zh_CN: 柠枺 (NingMo)",
                "fr: Clumsius Pavillion (clumsius)", "es: La Piedra (lapiedraomg)",
                "ru, uk: Beq4u", "ja: 梦泽 (MengZe2)", "id: ZiwoxYT");
    }

    @Override
    public List<String> getHeader(ExtrasPlayer player) {
        return List.of(BedrockLocale.OPTIONS.CREDITS, "");
    }

    @Override
    public FormImage getImage() {
        return FormImage.of(FormImage.Type.PATH, "textures/ui/permissions_member_star.png");
    }
}
