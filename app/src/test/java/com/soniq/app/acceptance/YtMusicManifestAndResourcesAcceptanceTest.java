package com.soniq.app.acceptance;

import org.junit.Assert;
import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.parsers.DocumentBuilderFactory;

/**
 * Pure-JVM acceptance verification for YT Music XML resources, widget layouts,
 * AndroidManifest components/deep-link filters, ProGuard keep rules, and
 * zero-runtime-dependency Gradle constraints.
 */
public class YtMusicManifestAndResourcesAcceptanceTest {

    private static final String ANDROID_NS = "http://schemas.android.com/apk/res/android";
    private static final String TOOLS_NS = "http://schemas.android.com/tools";

    private static Path repoRoot() {
        Path current = Paths.get("").toAbsolutePath().normalize();
        while (current != null) {
            if (Files.isRegularFile(current.resolve("settings.gradle.kts"))
                    && Files.isRegularFile(current.resolve("app/build.gradle.kts"))
                    && Files.isDirectory(current.resolve("soniq-base"))) {
                return current;
            }
            current = current.getParent();
        }
        throw new IllegalStateException("Could not locate Soniq-App repository root from "
                + Paths.get("").toAbsolutePath());
    }

    private static Document parseXml(Path path) throws Exception {
        Assert.assertTrue("Missing XML file: " + path, Files.isRegularFile(path));
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        return factory.newDocumentBuilder().parse(path.toFile());
    }

    private static int parseDp(String value) {
        Assert.assertNotNull("Expected dp dimension, got null", value);
        Assert.assertTrue("Expected dp unit in '" + value + "'", value.endsWith("dp"));
        return Integer.parseInt(value.substring(0, value.length() - 2).trim());
    }

    private static Map<String, Element> collectElementsById(Document doc) {
        Map<String, Element> out = new HashMap<>();
        NodeList all = doc.getElementsByTagName("*");
        for (int i = 0; i < all.getLength(); i++) {
            Element el = (Element) all.item(i);
            String id = el.getAttributeNS(ANDROID_NS, "id");
            if (id != null && !id.isEmpty()) {
                out.put(id, el);
            }
        }
        return out;
    }

    @Test
    public void colorsAndThemesDefineCohesiveYtMusicPaletteAndInheritBaseTheme() throws Exception {
        Path root = repoRoot();

        Document colorsDoc = parseXml(root.resolve("app/src/main/res/values/colors.xml"));
        NodeList colorNodes = colorsDoc.getElementsByTagName("color");
        Map<String, String> colors = new HashMap<>();
        for (int i = 0; i < colorNodes.getLength(); i++) {
            Element el = (Element) colorNodes.item(i);
            colors.put(el.getAttribute("name"), el.getTextContent().trim().toUpperCase());
        }

        Set<String> hexValues = new HashSet<>(colors.values());
        String[] requiredHexTokens = {
                "#FF030303", "#FF141414", "#FF212121", "#FF2B2B2B",
                "#FFFF0033", "#FF3EA6FF", "#FFFFFFFF", "#FFAAAAAA", "#FF888888"
        };
        for (String hex : requiredHexTokens) {
            Assert.assertTrue("colors.xml missing YT Music token " + hex + " (found " + hexValues + ")",
                    hexValues.contains(hex));
        }

        Document themesDoc = parseXml(root.resolve("app/src/main/res/values/themes.xml"));
        NodeList styleNodes = themesDoc.getElementsByTagName("style");
        Element appTheme = null;
        for (int i = 0; i < styleNodes.getLength(); i++) {
            Element style = (Element) styleNodes.item(i);
            if ("Theme.SoniqApp".equals(style.getAttribute("name"))) {
                appTheme = style;
                break;
            }
        }
        Assert.assertNotNull("themes.xml must define Theme.SoniqApp", appTheme);
        String parent = appTheme.getAttribute("parent");
        Assert.assertTrue("Theme.SoniqApp must inherit Theme.SoniqBase, got: " + parent,
                "@style/Theme.SoniqBase".equals(parent) || "Theme.SoniqBase".equals(parent));

        Map<String, String> items = new HashMap<>();
        NodeList itemNodes = appTheme.getElementsByTagName("item");
        for (int i = 0; i < itemNodes.getLength(); i++) {
            Element item = (Element) itemNodes.item(i);
            items.put(item.getAttribute("name"), item.getTextContent().trim());
        }
        Assert.assertTrue(items.containsKey("android:windowBackground"));
        Assert.assertTrue(items.containsKey("android:colorBackground"));
        Assert.assertTrue(items.containsKey("android:colorAccent"));
        Assert.assertTrue(items.containsKey("android:colorControlActivated"));

        Document stringsDoc = parseXml(root.resolve("app/src/main/res/values/strings.xml"));
        NodeList stringNodes = stringsDoc.getElementsByTagName("string");
        Map<String, String> strings = new HashMap<>();
        for (int i = 0; i < stringNodes.getLength(); i++) {
            Element el = (Element) stringNodes.item(i);
            strings.put(el.getAttribute("name"), el.getTextContent().trim());
        }
        Assert.assertEquals("Soniq Music", strings.get("app_name"));
        Assert.assertFalse(strings.getOrDefault("widget_action_previous", "").isEmpty());
        Assert.assertFalse(strings.getOrDefault("widget_action_play", "").isEmpty());
        Assert.assertFalse(strings.getOrDefault("widget_action_pause", "").isEmpty());
        Assert.assertFalse(strings.getOrDefault("widget_action_next", "").isEmpty());
    }

    @Test
    public void fullAndCompactWidgetLayoutsExposeAccessible48dpTouchTargetsAndRequiredControls() throws Exception {
        Path root = repoRoot();

        // Full 4x1 widget
        Document fullDoc = parseXml(root.resolve("app/src/main/res/layout/app_widget_now_playing.xml"));
        Map<String, Element> fullById = collectElementsById(fullDoc);

        Element fullRoot = fullById.get("@+id/widget_root");
        Element fullArt = fullById.get("@+id/widget_art");
        Element fullTitle = fullById.get("@+id/widget_title");
        Element fullSubtitle = fullById.get("@+id/widget_subtitle");
        Element fullPrev = fullById.get("@+id/widget_prev");
        Element fullToggle = fullById.get("@+id/widget_toggle");
        Element fullNext = fullById.get("@+id/widget_next");

        Assert.assertNotNull("Full widget must define widget_root", fullRoot);
        Assert.assertNotNull("Full widget must define widget_art", fullArt);
        Assert.assertNotNull("Full widget must define widget_title", fullTitle);
        Assert.assertNotNull("Full widget must define widget_subtitle", fullSubtitle);
        Assert.assertNotNull("Full widget must define widget_prev", fullPrev);
        Assert.assertNotNull("Full widget must define widget_toggle", fullToggle);
        Assert.assertNotNull("Full widget must define widget_next", fullNext);

        Assert.assertFalse("widget_root needs contentDescription",
                fullRoot.getAttributeNS(ANDROID_NS, "contentDescription").isEmpty());
        Assert.assertFalse("widget_art needs contentDescription",
                fullArt.getAttributeNS(ANDROID_NS, "contentDescription").isEmpty());

        Element[] fullButtons = {fullPrev, fullToggle, fullNext};
        for (Element btn : fullButtons) {
            int w = parseDp(btn.getAttributeNS(ANDROID_NS, "layout_width"));
            int h = parseDp(btn.getAttributeNS(ANDROID_NS, "layout_height"));
            Assert.assertTrue("Touch target width must be >= 48dp", w >= 48);
            Assert.assertTrue("Touch target height must be >= 48dp", h >= 48);
            Assert.assertFalse("Button must define contentDescription",
                    btn.getAttributeNS(ANDROID_NS, "contentDescription").isEmpty());
        }

        // Compact 2x1 widget
        Document compactDoc = parseXml(root.resolve("app/src/main/res/layout/app_widget_now_playing_compact.xml"));
        Map<String, Element> compactById = collectElementsById(compactDoc);

        Element compactRoot = compactById.get("@+id/widget_compact_root");
        Element compactArt = compactById.get("@+id/widget_compact_art");
        Element compactTitle = compactById.get("@+id/widget_compact_title");
        Element compactToggle = compactById.get("@+id/widget_compact_toggle");
        Element compactNext = compactById.get("@+id/widget_compact_next");

        Assert.assertNotNull("Compact widget must define widget_compact_root", compactRoot);
        Assert.assertNotNull("Compact widget must define widget_compact_art", compactArt);
        Assert.assertNotNull("Compact widget must define widget_compact_title", compactTitle);
        Assert.assertNotNull("Compact widget must define widget_compact_toggle", compactToggle);
        Assert.assertNotNull("Compact widget must define widget_compact_next", compactNext);

        Assert.assertFalse(compactRoot.getAttributeNS(ANDROID_NS, "contentDescription").isEmpty());
        Assert.assertFalse(compactArt.getAttributeNS(ANDROID_NS, "contentDescription").isEmpty());

        Element[] compactButtons = {compactToggle, compactNext};
        for (Element btn : compactButtons) {
            int w = parseDp(btn.getAttributeNS(ANDROID_NS, "layout_width"));
            int h = parseDp(btn.getAttributeNS(ANDROID_NS, "layout_height"));
            Assert.assertTrue("Compact touch target width must be >= 48dp", w >= 48);
            Assert.assertTrue("Compact touch target height must be >= 48dp", h >= 48);
            Assert.assertFalse("Compact button must define contentDescription",
                    btn.getAttributeNS(ANDROID_NS, "contentDescription").isEmpty());
        }

        // Widget provider metadata & Android Auto descriptor
        Document autoDesc = parseXml(root.resolve("app/src/main/res/xml/automotive_app_desc.xml"));
        NodeList usesNodes = autoDesc.getElementsByTagName("uses");
        Assert.assertTrue(usesNodes.getLength() >= 1);
        Assert.assertEquals("media", ((Element) usesNodes.item(0)).getAttribute("name"));
    }

    @Test
    public void androidManifestConfiguresSecurityThemeWidgetsAutoAndSplitDeepLinks() throws Exception {
        Path root = repoRoot();
        Document manifest = parseXml(root.resolve("app/src/main/AndroidManifest.xml"));

        Element application = (Element) manifest.getElementsByTagName("application").item(0);
        Assert.assertNotNull(application);
        Assert.assertEquals(".SoniqMusicApp", application.getAttributeNS(ANDROID_NS, "name"));
        Assert.assertEquals("false", application.getAttributeNS(ANDROID_NS, "usesCleartextTraffic"));
        Assert.assertEquals("@style/Theme.SoniqApp", application.getAttributeNS(ANDROID_NS, "theme"));

        // Verify default SoniqWidgetProvider is removed and both YT Music widgets are declared
        NodeList receivers = manifest.getElementsByTagName("receiver");
        boolean removedBaseWidget = false;
        boolean hasFullWidget = false;
        boolean hasCompactWidget = false;
        for (int i = 0; i < receivers.getLength(); i++) {
            Element r = (Element) receivers.item(i);
            String name = r.getAttributeNS(ANDROID_NS, "name");
            String toolsNode = r.getAttributeNS(TOOLS_NS, "node");
            if ("com.soniq.base.playback.SoniqWidgetProvider".equals(name) && "remove".equals(toolsNode)) {
                removedBaseWidget = true;
            } else if (".widget.YTMusicWidgetProvider".equals(name)
                    || "com.soniq.app.widget.YTMusicWidgetProvider".equals(name)) {
                hasFullWidget = true;
            } else if (".widget.YTMusicCompactWidgetProvider".equals(name)
                    || "com.soniq.app.widget.YTMusicCompactWidgetProvider".equals(name)) {
                hasCompactWidget = true;
            }
        }
        Assert.assertTrue("Manifest must remove com.soniq.base.playback.SoniqWidgetProvider", removedBaseWidget);
        Assert.assertTrue("Manifest must declare YTMusicWidgetProvider", hasFullWidget);
        Assert.assertTrue("Manifest must declare YTMusicCompactWidgetProvider", hasCompactWidget);

        // Verify Android Auto AppMediaBrowserService + automotive_app_desc meta-data
        NodeList services = manifest.getElementsByTagName("service");
        Element autoService = null;
        for (int i = 0; i < services.getLength(); i++) {
            Element s = (Element) services.item(i);
            String name = s.getAttributeNS(ANDROID_NS, "name");
            if (".auto.AppMediaBrowserService".equals(name)
                    || "com.soniq.app.auto.AppMediaBrowserService".equals(name)) {
                autoService = s;
                break;
            }
        }
        Assert.assertNotNull("Manifest must declare AppMediaBrowserService", autoService);
        Assert.assertEquals("true", autoService.getAttributeNS(ANDROID_NS, "exported"));
        Assert.assertEquals("mediaPlayback", autoService.getAttributeNS(ANDROID_NS, "foregroundServiceType"));
        NodeList metaData = autoService.getElementsByTagName("meta-data");
        boolean hasAutoDesc = false;
        for (int i = 0; i < metaData.getLength(); i++) {
            Element m = (Element) metaData.item(i);
            if ("android.media.browse.MediaBrowserService".equals(m.getAttributeNS(ANDROID_NS, "name"))
                    && "@xml/automotive_app_desc".equals(m.getAttributeNS(ANDROID_NS, "resource"))) {
                hasAutoDesc = true;
            }
        }
        Assert.assertTrue("AppMediaBrowserService must link @xml/automotive_app_desc", hasAutoDesc);

        // Verify MainActivity deep-link intent-filters split youtu.be from /watch-prefixed hosts
        NodeList activities = manifest.getElementsByTagName("activity");
        Element mainActivity = null;
        for (int i = 0; i < activities.getLength(); i++) {
            Element a = (Element) activities.item(i);
            String name = a.getAttributeNS(ANDROID_NS, "name");
            if (".MainActivity".equals(name) || "com.soniq.app.MainActivity".equals(name)) {
                mainActivity = a;
                break;
            }
        }
        Assert.assertNotNull("Manifest must declare MainActivity", mainActivity);
        NodeList filters = mainActivity.getElementsByTagName("intent-filter");
        boolean foundYoutuBeWithoutPathPrefix = false;
        boolean foundWebHostsWithPathPrefixes = false;
        for (int i = 0; i < filters.getLength(); i++) {
            Element filter = (Element) filters.item(i);
            NodeList dataNodes = filter.getElementsByTagName("data");
            List<String> hosts = new ArrayList<>();
            List<String> prefixes = new ArrayList<>();
            for (int j = 0; j < dataNodes.getLength(); j++) {
                Element d = (Element) dataNodes.item(j);
                String h = d.getAttributeNS(ANDROID_NS, "host");
                String p = d.getAttributeNS(ANDROID_NS, "pathPrefix");
                if (h != null && !h.isEmpty()) {
                    hosts.add(h);
                }
                if (p != null && !p.isEmpty()) {
                    prefixes.add(p);
                }
            }
            if (hosts.contains("youtu.be")) {
                Assert.assertTrue("youtu.be intent-filter must not share /watch pathPrefix restrictions",
                        prefixes.isEmpty());
                Assert.assertEquals("youtu.be intent-filter should isolate youtu.be host", 1, hosts.size());
                foundYoutuBeWithoutPathPrefix = true;
            }
            if (hosts.contains("music.youtube.com")) {
                Assert.assertFalse("YouTube Music filter must not mix youtu.be", hosts.contains("youtu.be"));
                Assert.assertTrue(hosts.contains("www.youtube.com"));
                Assert.assertTrue(hosts.contains("m.youtube.com"));
                Assert.assertTrue(prefixes.contains("/watch"));
                Assert.assertTrue(prefixes.contains("/playlist"));
                Assert.assertTrue(prefixes.contains("/shorts"));
                Assert.assertTrue(prefixes.contains("/live"));
                Assert.assertTrue(prefixes.contains("/browse"));
                Assert.assertTrue(prefixes.contains("/channel"));
                foundWebHostsWithPathPrefixes = true;
            }
        }
        Assert.assertTrue("Missing dedicated youtu.be intent-filter", foundYoutuBeWithoutPathPrefix);
        Assert.assertTrue("Missing YouTube/YT Music pathPrefix intent-filter", foundWebHostsWithPathPrefixes);
    }

    @Test
    public void proguardRulesKeepRequiredEntryPoints() throws Exception {
        Path root = repoRoot();
        String proguard = readUtf8(root.resolve("app/proguard-rules.pro"));

        String[] requiredClasses = {
                "com.soniq.app.SoniqMusicApp",
                "com.soniq.app.MainActivity",
                "com.soniq.app.auto.AppMediaBrowserService",
                "com.soniq.app.widget.YTMusicWidgetProvider",
                "com.soniq.app.widget.YTMusicCompactWidgetProvider"
        };
        for (String cls : requiredClasses) {
            Assert.assertTrue("proguard-rules.pro must keep " + cls,
                    proguard.contains("-keep class " + cls));
        }
    }

    @Test
    public void gradleBuildFilesEnforceZeroThirdPartyRuntimeDependencies() throws Exception {
        Path root = repoRoot();
        String baseGradle = readUtf8(root.resolve("soniq-base/build.gradle.kts"));
        String appGradle = readUtf8(root.resolve("app/build.gradle.kts"));

        List<String> baseImpls = extractImplementationArgs(baseGradle);
        Assert.assertTrue(":soniq-base must have zero implementation dependencies, found " + baseImpls,
                baseImpls.isEmpty());

        List<String> appImpls = extractImplementationArgs(appGradle);
        Assert.assertEquals(":app must declare only project(\":soniq-base\") as runtime implementation, found " + appImpls,
                1, appImpls.size());
        Assert.assertTrue("Expected project(\":soniq-base\"), found " + appImpls.get(0),
                appImpls.get(0).contains("\":soniq-base\""));
    }

    private static String readUtf8(Path path) throws Exception {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    private static List<String> extractImplementationArgs(String gradleText) {
        Pattern pattern = Pattern.compile("(?m)^\\s*implementation\\(([^)]+)\\)");
        Matcher matcher = pattern.matcher(gradleText);
        List<String> out = new ArrayList<>();
        while (matcher.find()) {
            out.add(matcher.group(1).trim());
        }
        return out;
    }
}
