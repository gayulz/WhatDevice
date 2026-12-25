package com.whatdevice;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

public class DeviceDataTest {
    public static void main(String[] args) throws Exception {
        Map<String, String> expected = Map.ofEntries(
                Map.entry("iPhone17,5", "iPhone 16e"),
                Map.entry("iPhone18,1", "iPhone 17 Pro"),
                Map.entry("iPhone18,2", "iPhone 17 Pro Max"),
                Map.entry("iPhone18,3", "iPhone 17"),
                Map.entry("iPhone18,4", "iPhone Air"),
                Map.entry("iPhone18,5", "iPhone 17e"),
                Map.entry("iPhone19,2", "iPhone 18 Pro"),
                Map.entry("iPhone19,3", "iPhone 18 Pro Max"),
                Map.entry("iPhone19,4", "iPhone Duo"),
                Map.entry("iPhone19,7", "iPhone 18 Pro Max"));
        Map<String, String> data = DeviceCatalog.loadMergedData();
        for (var entry : expected.entrySet()) {
            assert entry.getValue().equals(data.get(entry.getKey())) : entry.getKey();
        }

        Map<String, String> newDevices = Map.ofEntries(
                Map.entry("iPad19,1", "iPad mini (A20 Pro) (Wi-Fi)"),
                Map.entry("iPad19,2", "iPad mini (A20 Pro) (Wi-Fi + Cellular)"),
                Map.entry("iPad17,1", "iPad Pro 11-inch (M5) (Wi-Fi)"),
                Map.entry("iPad17,2", "iPad Pro 11-inch (M5) (Wi-Fi + Cellular)"),
                Map.entry("iPad17,3", "iPad Pro 13-inch (M5) (Wi-Fi)"),
                Map.entry("iPad17,4", "iPad Pro 13-inch (M5) (Wi-Fi + Cellular)"),
                Map.entry("Watch8,1", "Apple Watch Ultra 4 (GPS + Cellular)"),
                Map.entry("Watch8,2", "Apple Watch Series 12 (GPS)"),
                Map.entry("Watch8,3", "Apple Watch Series 12 (GPS)"),
                Map.entry("Watch8,4", "Apple Watch Series 12 (GPS + Cellular)"),
                Map.entry("Watch8,5", "Apple Watch Series 12 (GPS + Cellular)"));
        Map<String, String> correctedIpads = Map.ofEntries(
                Map.entry("iPad13,4", "iPad Pro 11-inch (3rd generation) (M1)"),
                Map.entry("iPad13,5", "iPad Pro 11-inch (3rd generation) (M1)"),
                Map.entry("iPad13,6", "iPad Pro 11-inch (3rd generation) (M1)"),
                Map.entry("iPad13,7", "iPad Pro 11-inch (3rd generation) (M1)"),
                Map.entry("iPad16,5", "iPad Pro 13-inch (M4) (Wi-Fi)"),
                Map.entry("iPad16,6", "iPad Pro 13-inch (M4) (Wi-Fi + Cellular)"));
        for (var entry : newDevices.entrySet()) {
            assert entry.getValue().equals(data.get(entry.getKey())) : entry.getKey();
        }
        for (var entry : correctedIpads.entrySet()) {
            assert entry.getValue().equals(data.get(entry.getKey())) : entry.getKey();
        }

        List<BuildSite.Device> devices = DeviceCatalog.buildDevices(data);
        for (String identifier : java.util.stream.Stream.concat(
                java.util.stream.Stream.concat(expected.keySet().stream(), newDevices.keySet().stream()),
                correctedIpads.keySet().stream()).toList()) {
            assert devices.stream().filter(d -> d.identifier.equals(identifier)).count() == 1
                    : identifier;
        }
        for (var entry : newDevices.entrySet()) {
            assert entry.getValue().equals(devices.stream()
                    .filter(d -> d.identifier.equals(entry.getKey())).findFirst().orElseThrow().name)
                    : entry.getKey();
        }
        for (var entry : correctedIpads.entrySet()) {
            assert entry.getValue().equals(devices.stream()
                    .filter(d -> d.identifier.equals(entry.getKey())).findFirst().orElseThrow().name)
                    : entry.getKey();
        }
        verifyIpadCorrectionMerge(correctedIpads);
        verifyNameCorrections();
        assert "MacBook Neo (A18 Pro, 2026)".equals(data.get("Mac17,5"));
        assert DeviceCatalog.toKorean("MacBook Neo (A18 Pro, 2026)").equals("맥북 네오 (A18 프로, 2026)");
        assert DeviceCatalog.toKorean("1st Gen iPod").equals("1세대 아이팟");
        assert DeviceCatalog.toKorean("2nd Gen iPad").equals("2세대 아이패드");
        assert DeviceCatalog.toKorean("iPad 11th Gen (A16) (WiFi)").equals("아이패드 11세대 (A16) (와이파이)");
        assert DeviceCatalog.toKorean("iPad Pro 11-inch (3rd generation) (M1)").equals("아이패드 프로 11인치 (3세대) (M1)");
        verifyDeviceOrder();
        assert devices.stream().filter(d -> d.name.equals("iPhone 18 Pro Max")).count() == 2;
        assert DeviceCatalog.toKorean("iPhone Duo").equals("아이폰 듀오");
        assert DeviceCatalog.toKorean("iPhone Air").equals("아이폰 에어");
        assert DeviceCatalog.toKorean("iPhone 18 Pro Max").equals("아이폰 18 프로 맥스");
        for (String identifier : List.of("i386", "x86_64", "arm64")) {
            assert "iPhone Simulator".equals(data.get(identifier)) : identifier;
        }
        assert BuildSite.readDeviceDetails("iPhone15,2").contains("A16 Bionic");
        assert BuildSite.readDeviceDetails("iPhone19,2").contains("A20 Pro");
        assert BuildSite.readDeviceDetails("iPhone19,3").contains("글로벌형");
        assert BuildSite.readDeviceDetails("iPhone19,3").equals(BuildSite.readDeviceDetails("iPhone19,7"));
        assert BuildSite.readDeviceDetails("iPhone19,4").contains("폴딩 디스플레이");
        assert BuildSite.readDeviceDetails("i386").isEmpty();
        String introduction = BuildSite.readContent("home-intro.html");
        String directory = CategoryPages.homeSections(CategoryPages.groupByCategory(devices), introduction);
        assert directory.indexOf("id=\"directory\"") < directory.indexOf("id=\"lookup-guide\"");
        assert directory.indexOf("id=\"lookup-guide\"") < directory.indexOf("class=\"home-category\"");
        // Mac: Apple 지원 문서 기준 보강. 두 식별자 체계(MacBookPro18,3 · Mac14,2)와 iMac 접두어가 모두 Mac 으로 묶인다.
        assert "MacBook Pro (14-inch, 2021)".equals(data.get("MacBookPro18,3"));
        assert "MacBook Air (M2, 2022)".equals(data.get("Mac14,2"));
        assert data.get("MacBookPro15,1").contains(" / ") : "여러 판매 모델이 쓰는 식별자는 이름을 잇는다";
        for (String identifier : List.of("MacBookPro18,3", "Mac14,2", "iMac21,1", "Macmini9,1", "iMacPro1,1")) {
            assert "Mac".equals(DeviceCatalog.categoryOf(identifier)) : identifier;
        }
        assert DeviceCatalog.toKorean("iPad Pro 12.9 inch 5th Gen").equals("아이패드 프로 12.9인치 5세대");
        assert DeviceCatalog.toKorean("MacBook Pro (14-inch, 2021)").equals("맥북 프로 (14인치, 2021)");
        assert DeviceCatalog.toKorean("iMac (24-inch, M1, 2021)").startsWith("아이맥 ");
        assert DeviceCatalog.toKorean("Mac Studio (2022)").equals("맥 스튜디오 (2022)");
        assert DeviceCatalog.toKorean("Mac mini (M1, 2020)").equals("맥 미니 (M1, 2020)");
        System.out.println("최신 iPhone·iPad·Apple Watch 식별자·iPad 오기 교정·중복 모델·한글 표기 검증 통과");

        verifyAds(devices);
        verifySeoMarkup(devices);
        verifySeoFiles(devices);
        verifyMacHub(devices);
    }

    /** 재동기화로 같은 오기가 돌아올 때만 교정하고, 이후 원본 값과 다른 식별자는 보존한다. */
    private static void verifyIpadCorrectionMerge(Map<String, String> correctedIpads) throws Exception {
        Path temp = Files.createTempDirectory("whatdevice-data-test-");
        Path mirror = temp.resolve("devices.txt");
        Path supplement = temp.resolve("devices-supplement.txt");
        try {
            Files.writeString(mirror, """
                    iPad13,4 : iPad Pro 11 inch 5th Gen
                    iPad13,5 : iPad Pro 11 inch 5th Gen
                    iPad13,6 : iPad Pro 11 inch 5th Gen
                    iPad13,7 : iPad Pro 11 inch 5th Gen
                    iPad16,5 : iPad Pro 12.9 inch 7th Gen (WiFi)
                    iPad16,6 : iPad Pro 12.9 inch 7th Gen (WiFi+Cellular)
                    iPad13,8 : iPad Pro 12.9 inch 5th Gen
                    iPad14,8 : iPad Air 11 inch 6th Gen (WiFi)
                    """);
            Files.writeString(supplement, """
                    iPad13,8 : supplement must not replace the mirror
                    iPad19,1 : iPad mini (A20 Pro) (Wi-Fi)
                    """);
            Map<String, String> stale = DeviceCatalog.loadMergedData(mirror, supplement);
            for (var entry : correctedIpads.entrySet()) {
                assert entry.getValue().equals(stale.get(entry.getKey())) : entry.getKey();
            }
            assert "iPad Pro 12.9 inch 5th Gen (M1)".equals(stale.get("iPad13,8"));
            assert "iPad Air 11 inch 6th Gen (M2) (WiFi)".equals(stale.get("iPad14,8"));
            assert "iPad mini (A20 Pro) (Wi-Fi)".equals(stale.get("iPad19,1"));
            List<BuildSite.Device> staleDevices = DeviceCatalog.buildDevices(stale);
            for (String identifier : stale.keySet()) {
                assert staleDevices.stream().filter(d -> d.identifier.equals(identifier)).count() == 1
                        : identifier;
            }

            Files.writeString(mirror, """
                    iPad13,4 : iPad Pro 11-inch (3rd generation) (M1)
                    iPad13,5 : iPad Pro 11-inch (3rd generation) (M1)
                    iPad13,6 : iPad Pro 11-inch (3rd generation) (M1)
                    iPad13,7 : iPad Pro 11-inch (3rd generation) (M1)
                    iPad16,5 : iPad Pro 13-inch (M4) (Wi-Fi)
                    iPad16,6 : iPad Pro 13-inch (M4) (Wi-Fi + Cellular)
                    iPad13,8 : mirror's unrelated value
                    iPad14,8 : iPad Air 11-inch (M2)
                    Watch5,9 : Apple Watch SE (1st generation) 40mm case (GPS)
                    """);
            Map<String, String> refreshed = DeviceCatalog.loadMergedData(mirror, supplement);
            for (var entry : correctedIpads.entrySet()) {
                assert entry.getValue().equals(refreshed.get(entry.getKey())) : entry.getKey();
            }
            assert "mirror's unrelated value".equals(refreshed.get("iPad13,8"));
            assert "iPad Air 11-inch (M2)".equals(refreshed.get("iPad14,8"));
            assert "Apple Watch SE (1st generation) 40mm case (GPS)".equals(refreshed.get("Watch5,9"));

            Files.writeString(mirror, "iPad13,4 : upstream alternate label\n");
            assert "upstream alternate label".equals(
                    DeviceCatalog.loadMergedData(mirror, supplement).get("iPad13,4"));
        } finally {
            Files.deleteIfExists(mirror);
            Files.deleteIfExists(supplement);
            Files.deleteIfExists(temp);
        }
    }

    /** 원본의 옛 표기는 칩, SE 세대, 오타를 고친다. */
    private static void verifyNameCorrections() throws Exception {
        // {식별자, data/devices.txt 의 표기, 기대하는 표기}
        String[][] cases = {
                {"Watch5,9", "Apple Watch SE 40mm case (GPS)", "Apple Watch SE 1st Gen 40mm case (GPS)"},
                {"Watch5,10", "Apple Watch SE 44mm case (GPS)", "Apple Watch SE 1st Gen 44mm case (GPS)"},
                {"Watch5,11", "Apple Watch SE 40mm case (GPS+Cellular)", "Apple Watch SE 1st Gen 40mm case (GPS+Cellular)"},
                {"Watch5,12", "Apple Watch SE 44mm case (GPS+Cellular)", "Apple Watch SE 1st Gen 44mm case (GPS+Cellular)"},
                {"Watch6,10", "Apple Watch SE 40mm case (GPS)", "Apple Watch SE 2nd Gen 40mm case (GPS)"},
                {"Watch6,11", "Apple Watch SE 44mm case (GPS)", "Apple Watch SE 2nd Gen 44mm case (GPS)"},
                {"Watch6,12", "Apple Watch SE 40mm case (GPS+Cellular)", "Apple Watch SE 2nd Gen 40mm case (GPS+Cellular)"},
                {"Watch6,13", "Apple Watch SE 44mm case (GPS+Cellular)", "Apple Watch SE 2nd Gen 44mm case (GPS+Cellular)"},
                {"Watch7,19", "Apple Watch Series 11 42mm case (GPS+Celllular)", "Apple Watch Series 11 42mm case (GPS+Cellular)"},
                {"Watch7,20", "Apple Watch Series 11 46mm case (GPS+Celllular)", "Apple Watch Series 11 46mm case (GPS+Cellular)"},
                {"iPad8,1", "iPad Pro 11 inch 3rd Gen (WiFi)", "iPad Pro 11 inch 1st Gen (WiFi)"},
                {"iPad8,2", "iPad Pro 11 inch 3rd Gen (1TB, WiFi)", "iPad Pro 11 inch 1st Gen (1TB, WiFi)"},
                {"iPad8,3", "iPad Pro 11 inch 3rd Gen (WiFi+Cellular)", "iPad Pro 11 inch 1st Gen (WiFi+Cellular)"},
                {"iPad8,4", "iPad Pro 11 inch 3rd Gen (1TB, WiFi+Cellular)", "iPad Pro 11 inch 1st Gen (1TB, WiFi+Cellular)"},
                {"iPad8,9", "iPad Pro 11 inch 4th Gen (WiFi)", "iPad Pro 11 inch 2nd Gen (WiFi)"},
                {"iPad8,10", "iPad Pro 11 inch 4th Gen (WiFi+Cellular)", "iPad Pro 11 inch 2nd Gen (WiFi+Cellular)"},
                {"iPad6,11", "iPad (2017)", "iPad 5th Gen (2017)"},
                {"iPad6,12", "iPad (2017)", "iPad 5th Gen (2017)"},
                {"iPad13,8", "iPad Pro 12.9 inch 5th Gen", "iPad Pro 12.9 inch 5th Gen (M1)"},
                {"iPad13,9", "iPad Pro 12.9 inch 5th Gen", "iPad Pro 12.9 inch 5th Gen (M1)"},
                {"iPad13,10", "iPad Pro 12.9 inch 5th Gen", "iPad Pro 12.9 inch 5th Gen (M1)"},
                {"iPad13,11", "iPad Pro 12.9 inch 5th Gen", "iPad Pro 12.9 inch 5th Gen (M1)"},
                {"iPad13,16", "iPad Air 5th Gen (WiFi)", "iPad Air 5th Gen (M1) (WiFi)"},
                {"iPad13,17", "iPad Air 5th Gen (WiFi+Cellular)", "iPad Air 5th Gen (M1) (WiFi+Cellular)"},
                {"iPad14,3", "iPad Pro 11 inch 4th Gen (WiFi)", "iPad Pro 11 inch 4th Gen (M2) (WiFi)"},
                {"iPad14,4", "iPad Pro 11 inch 4th Gen (WiFi+Cellular)", "iPad Pro 11 inch 4th Gen (M2) (WiFi+Cellular)"},
                {"iPad14,5", "iPad Pro 12.9 inch 6th Gen (WiFi)", "iPad Pro 12.9 inch 6th Gen (M2) (WiFi)"},
                {"iPad14,6", "iPad Pro 12.9 inch 6th Gen (WiFi+Cellular)", "iPad Pro 12.9 inch 6th Gen (M2) (WiFi+Cellular)"},
                {"iPad14,8", "iPad Air 11 inch 6th Gen (WiFi)", "iPad Air 11 inch 6th Gen (M2) (WiFi)"},
                {"iPad14,9", "iPad Air 11 inch 6th Gen (WiFi+Cellular)", "iPad Air 11 inch 6th Gen (M2) (WiFi+Cellular)"},
                {"iPad14,10", "iPad Air 13 inch 6th Gen (WiFi)", "iPad Air 13 inch 6th Gen (M2) (WiFi)"},
                {"iPad14,11", "iPad Air 13 inch 6th Gen (WiFi+Cellular)", "iPad Air 13 inch 6th Gen (M2) (WiFi+Cellular)"},
                {"iPad15,3", "iPad Air 11-inch 7th Gen (WiFi)", "iPad Air 11-inch 7th Gen (M3) (WiFi)"},
                {"iPad15,4", "iPad Air 11-inch 7th Gen (WiFi+Cellular)", "iPad Air 11-inch 7th Gen (M3) (WiFi+Cellular)"},
                {"iPad15,5", "iPad Air 13-inch 7th Gen (WiFi)", "iPad Air 13-inch 7th Gen (M3) (WiFi)"},
                {"iPad15,6", "iPad Air 13-inch 7th Gen (WiFi+Cellular)", "iPad Air 13-inch 7th Gen (M3) (WiFi+Cellular)"},
                {"iPad15,7", "iPad 11th Gen (WiFi)", "iPad 11th Gen (A16) (WiFi)"},
                {"iPad15,8", "iPad 11th Gen (WiFi+Cellular)", "iPad 11th Gen (A16) (WiFi+Cellular)"},
                {"iPad16,1", "iPad mini 7th Gen (WiFi)", "iPad mini 7th Gen (A17 Pro) (WiFi)"},
                {"iPad16,2", "iPad mini 7th Gen (WiFi+Cellular)", "iPad mini 7th Gen (A17 Pro) (WiFi+Cellular)"},
                {"iPad16,3", "iPad Pro 11 inch 5th Gen (WiFi)", "iPad Pro 11 inch 5th Gen (M4) (WiFi)"},
                {"iPad16,4", "iPad Pro 11 inch 5th Gen (WiFi+Cellular)", "iPad Pro 11 inch 5th Gen (M4) (WiFi+Cellular)"},
                {"iPad16,8", "iPad Air 11-inch 8th Gen (WiFi)", "iPad Air 11-inch 8th Gen (M4) (WiFi)"},
                {"iPad16,9", "iPad Air 11-inch 8th Gen (WiFi+Cellular)", "iPad Air 11-inch 8th Gen (M4) (WiFi+Cellular)"},
                {"iPad16,10", "iPad Air 13-inch 8th Gen (WiFi)", "iPad Air 13-inch 8th Gen (M4) (WiFi)"},
                {"iPad16,11", "iPad Air 13-inch 8th Gen (WiFi+Cellular)", "iPad Air 13-inch 8th Gen (M4) (WiFi+Cellular)"},
        };
        Path temp = Files.createTempDirectory("whatdevice-correction-test-");
        Path mirror = temp.resolve("devices.txt");
        Path supplement = temp.resolve("devices-supplement.txt");
        try {
            StringBuilder lines = new StringBuilder();
            for (String[] c : cases) {
                lines.append(c[0]).append(" : ").append(c[1]).append('\n');
            }
            Files.writeString(mirror, lines);
            Files.writeString(supplement, "");
            Map<String, String> merged = DeviceCatalog.loadMergedData(mirror, supplement);
            for (String[] c : cases) {
                assert c[2].equals(merged.get(c[0])) : c[0] + " " + merged.get(c[0]);
            }
        } finally {
            Files.deleteIfExists(mirror);
            Files.deleteIfExists(supplement);
            Files.deleteIfExists(temp);
        }
    }

    /** 최신이 위. Mac 만 "MacNN,N" 체계를 옛 제품군 체계보다 앞에 둔다. */
    private static void verifyDeviceOrder() {
        List<String> order = DeviceCatalog.buildDevices(Map.of(
                        "iMac21,1", "iMac (24-inch, M1, 2021)",
                        "MacBookPro18,3", "MacBook Pro (14-inch, 2021)",
                        "Mac13,1", "Mac Studio (2022)",
                        "Mac17,8", "MacBook Pro (16-inch, M5 Pro or M5 Max)",
                        "iPhone9,3", "iPhone 7",
                        "iPhone19,7", "iPhone 18 Pro Max",
                        "iPhone15,2", "iPhone 14 Pro"))
                .stream().map(d -> d.identifier).toList();
        assert order.equals(List.of("Mac17,8", "Mac13,1", "iMac21,1", "MacBookPro18,3",
                "iPhone19,7", "iPhone15,2", "iPhone9,3")) : order;
    }

    /** Mac 허브: 제품군 순서로 묶고, 어디에도 없는 Mac 은 "기타"에 남긴다. */
    private static void verifyMacHub(List<BuildSite.Device> devices) throws Exception {
        List<BuildSite.Device> macs = devices.stream().filter(d -> d.category.equals("Mac")).toList();
        String html = CategoryPages.macLineSections(macs);

        List<String> headings = matches(html, "<h2>([^<]+) <span");
        assert headings.equals(List.of("MacBook Pro", "MacBook Air", "MacBook Neo", "MacBook",
                "iMac", "Mac mini", "Mac Studio", "Mac Pro")) : headings;
        assert matches(html, "href=\"#([^\"]+)\"").equals(matches(html, "id=\"([^\"]+)\"")) : "목차와 제품군 앵커";
        assert matches(html, "href=\"#([^\"]+)\"").size() == headings.size();
        for (String section : matches(html, "(?s)<section (.*?)</section>")) {
            assert matches(section, "(\\d+)종</span>").equals(List.of(String.valueOf(count(section, "<li>")))) : "제품군 종수";
        }
        assert count(html, "<li>") == macs.size() : "제품군으로 나눠도 링크 수 유지";
        assert count(html, "kakao_ad_area") == 2 : "목록 중간 광고 1개(PC와 모바일 쌍)";
        assert matches(html, "(?s)id=\"imac\">(.*?)</section>").get(0).contains("imacpro1-1.html") : "iMac Pro 는 iMac 에";
        assert matches(html, "(?s)id=\"macbook-neo\">(.*?)</section>").get(0).contains("mac17-5.html");

        String other = CategoryPages.macLineSections(List.of(new BuildSite.Device(
                "MacBook Ultra (2027)", "Mac99,1", "mac99-1", "Mac", "맥북 울트라 (2027)", "Mac99")));
        assert matches(other, "<h2>([^<]+) <span").equals(List.of("기타")) && other.contains("mac99-1.html") : other;

        // 제목, h1, 설명, 첫 문단이 "맥북"과 "모델명"으로 찾는 검색을 받는다.
        String page = CategoryPages.hubHtml("Mac", macs, "{{TITLE}}\n{{DESCRIPTION}}\n{{MAIN}}");
        String[] head = page.split("\n", 3);
        for (String text : List.of(head[0], head[1], matches(page, "<h1>(.*?)</h1>").get(0),
                matches(page, "<p class=\"lead\">(.*?)</p>").get(0))) {
            assert text.contains("맥북") && text.contains("모델명") : text;
        }
        String ipad = CategoryPages.hubHtml("iPad",
                devices.stream().filter(d -> d.category.equals("iPad")).toList(), "{{MAIN}}");
        assert ipad.contains("<h2>iPad16,x 계열</h2>") && !ipad.contains("mac-line") : "다른 허브는 계열별 유지";
        System.out.println("이름 교정, 정렬, Mac 허브 제품군 검증 통과");
    }

    private static List<String> matches(String text, String regex) {
        return java.util.regex.Pattern.compile(regex).matcher(text).results().map(m -> m.group(1)).toList();
    }

    /** 광고 마크업: 발급된 슬롯은 PC·모바일 쌍으로 나오고, 없는 슬롯은 빈 문자열이다. */
    private static void verifyAds(List<BuildSite.Device> devices) {
        String label = "<p class=\"ad-label\">광고</p>";
        for (int slot = 0; slot < Ads.AD_SLOTS.length; slot++) {
            String ad = Ads.adSlotHtml(slot);
            assert ad.startsWith("<aside class=\"ad-slot\" aria-label=\"광고\" ") && !ad.contains("aria-hidden");
            assert count(ad, "class=\"kakao_ad_area") == 2 : "slot " + slot;
            assert count(ad, label) == 1 && ad.indexOf(label) < ad.indexOf("<ins") : "애드핏 광고 표시";
        }
        assert Ads.adSlotHtml(Ads.AD_SLOTS.length).isEmpty();
        String coupang = Ads.coupangHtml();
        assert coupang.startsWith("<aside class=\"coupang-slot\" aria-label=\"광고\">");
        assert count(coupang, label) == 1 : "쿠팡 광고 표시";
        int note = coupang.indexOf("<p class=\"coupang-note\">이 사이트는 쿠팡 파트너스 활동의 일환으로, "
                + "이에 따른 일정액의 수수료를 제공받습니다.</p>");
        assert note >= 0 && coupang.indexOf(label) < note && note < coupang.indexOf("<script>")
                : "쿠팡 광고 표시와 수수료 문구 순서";

        // 허브는 계열별 소제목으로 나뉘고, 긴 목록에만 광고 1개가 들어간다.
        List<BuildSite.Device> longList = devices.subList(0, CategoryPages.MID_AD_MIN_ITEMS);
        String split = CategoryPages.familySections(longList);
        assert count(split, "kakao_ad_area") == 2 : "긴 허브 목록은 광고 1개(PC·모바일 쌍)";
        assert count(split, "<li>") == longList.size() : "계열로 나눠도 링크 수 유지";
        assert count(split, "<h2>") == longList.stream().map(d -> d.familyKey).distinct().count();
        String whole = CategoryPages.familySections(devices.subList(0, CategoryPages.MID_AD_MIN_ITEMS - 1));
        assert count(whole, "kakao_ad_area") == 0 : "짧은 허브 목록은 광고 없음";
        String iphone = CategoryPages.familySections(devices.stream().filter(d -> d.category.equals("iPhone")).toList());
        assert iphone.contains("<h2>iPhone15,x 계열</h2>") && iphone.contains("iPhone 14 Pro") : "계열 소제목";
        System.out.println("광고 슬롯·허브 목록 분할 검증 통과");
    }

    /** JSON-LD·검색용 문구: 화면 FAQ 와 FAQPage 가 같은 문구에서 나오고, 스크립트 종료 태그가 새지 않는다. */
    private static void verifySeoMarkup(List<BuildSite.Device> devices) {
        BuildSite.Device pro = devices.stream().filter(d -> d.identifier.equals("iPhone15,2")).findFirst().get();
        List<BuildSite.Device> family = devices.stream().filter(d -> d.familyKey.equals(pro.familyKey)).toList();
        List<String[]> faq = SeoMarkup.deviceFaq(pro, family, "../");
        assert faq.size() == 3 : "계열에 형제가 있으면 FAQ 3문항";
        assert SeoMarkup.deviceFaq(pro, List.of(pro), "../").size() == 2 : "형제가 없으면 FAQ 2문항";

        String json = SeoMarkup.faqPage(faq);
        assert json.contains("아이폰 14 프로") && json.contains("FAQPage") : json;
        assert !json.contains("<") && !json.contains(">") : "JSON-LD 텍스트에 태그가 남음";
        assert SeoMarkup.faqHtml(faq).contains("<code class=\"mono\">iPhone15,2</code>");

        String script = SeoMarkup.script(SeoMarkup.webSite(), SeoMarkup.breadcrumb(
                new String[]{"홈", BuildSite.SITE_URL + "/"}, new String[]{"iPhone", BuildSite.SITE_URL + "/category/iphone.html"}));
        assert script.startsWith("<script type=\"application/ld+json\">") && script.endsWith("</script>\n");
        assert count(script, "\"position\"") == 2 && count(script, "</script>") == 1 : script;

        BuildSite.Device air = devices.stream().filter(d -> d.identifier.equals("Mac14,2")).findFirst().get();
        String macFaq = SeoMarkup.deviceFaq(air, List.of(air), "../").get(1)[1];
        assert macFaq.contains("hw.model") && !macFaq.contains("hw.machine") : "Mac 은 hw.model 로 안내";
        assert SeoMarkup.title(pro).contains("아이폰 14 프로") && SeoMarkup.title(pro).contains("iPhone15,2");
        assert SeoMarkup.description(pro, family.size()).contains("iPhone15,x 계열 " + family.size() + "종");
        assert !SeoMarkup.description(pro, 1).contains("계열");
        BuildSite.Device simulator = devices.stream().filter(d -> d.identifier.equals("arm64")).findFirst().get();
        assert !SeoMarkup.description(simulator, 1).contains("null");
        assert !SeoMarkup.verificationMetas().contains("content=\"\"") : "빈 소유확인 코드로 메타가 나옴";
        System.out.println("JSON-LD·기기 상세 문구 검증 통과");
    }

    /** llms·CSV·사이트맵: 기기 수만큼 행이 있고, 콤마가 든 식별자가 CSV 칸을 깨지 않는다. */
    private static void verifySeoFiles(List<BuildSite.Device> devices) throws Exception {
        var byCategory = CategoryPages.groupByCategory(devices);
        String csv = SeoFiles.csv(devices);
        assert csv.lines().count() == devices.size() + 1 : "CSV 헤더 + 기기 수";
        assert csv.contains("\"iPhone15,2\",\"iPhone 14 Pro\",\"아이폰 14 프로\",\"iPhone\"") : "CSV 인용";
        String full = SeoFiles.llmsFull(byCategory);
        assert count(full, "\n- ") == devices.size() : "llms-full 에 기기 전부";
        assert full.contains("- iPhone15,2 — iPhone 14 Pro (아이폰 14 프로)");
        String llms = SeoFiles.llms(byCategory);
        assert llms.startsWith("# WhatDevice\n\n> ") && llms.contains("llms-full.txt") && llms.contains("iphone-model-check");
        String sitemap = SeoFiles.sitemap(devices, byCategory);
        assert count(sitemap, "<loc>") == 1 + ContentPages.PAGES.length + byCategory.size() + devices.size();
        for (String[] p : ContentPages.PAGES) {
            assert java.nio.file.Files.exists(BuildSite.CONTENT.resolve(p[3])) : p[3];
        }
        for (String category : byCategory.keySet()) {
            assert !CategoryPages.introduction(category).isEmpty() : "허브 소개문 없음: " + category;
        }
        System.out.println("llms·CSV·사이트맵·허브 소개문 검증 통과");
    }

    private static int count(String text, String needle) {
        return text.split(java.util.regex.Pattern.quote(needle), -1).length - 1;
    }
}
