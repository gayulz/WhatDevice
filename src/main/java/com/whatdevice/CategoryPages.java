package com.whatdevice;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 카테고리 허브 페이지(dist/category/{슬러그}.html) 생성 담당.
 *
 * <p>존재 이유는 SEO 다. 홈은 검색창만 두고 결과를 JS 로 그리므로, 크롤러가 받는 HTML 에는
 * 기기 상세 페이지로 가는 링크가 하나도 없었다. 그 결과 232개 기기 페이지가 sitemap 에만 있고
 * 내부 링크상 고아가 되어 색인되지 않았다(GSC 확인: "참조 페이지 감지된 페이지 없음").
 *
 * <p>이 클래스의 책임은 홈 → 카테고리 허브 → 기기 상세 로 이어지는 크롤 경로를 만드는 것 하나다.
 * 기기 상세 페이지 생성은 BuildSite 가 계속 맡는다.
 */
final class CategoryPages {

    /**
     * 홈에서 카테고리마다 보여줄 기기 수. 0이면 전체를 나열한다.
     * 12 같은 양수로 두면 미리보기만 내고 나머지는 허브 페이지가 맡는다.
     */
    static final int HOME_PREVIEW = 0;

    private CategoryPages() {
    }

    /** 카테고리명 → URL 슬러그. "iPhone" → "iphone" */
    static String slugOf(String category) {
        return category.toLowerCase();
    }

    /** base(상대경로 접두어) 기준 카테고리 허브 링크. */
    static String href(String base, String category) {
        return base + "category/" + slugOf(category) + ".html";
    }

    /**
     * 기기를 카테고리별로 묶는다. BuildSite.CATEGORIES 선언 순서를 따르고,
     * 해당 기기가 하나도 없는 카테고리는 빈 허브가 생기지 않도록 제외한다.
     */
    static Map<String, List<BuildSite.Device>> groupByCategory(List<BuildSite.Device> devices) {
        Map<String, List<BuildSite.Device>> map = new LinkedHashMap<>();
        for (String category : BuildSite.CATEGORIES) {
            List<BuildSite.Device> list = new ArrayList<>();
            for (BuildSite.Device d : devices) {
                if (d.category.equals(category)) {
                    list.add(d);
                }
            }
            if (!list.isEmpty()) {
                map.put(category, list);
            }
        }
        return map;
    }

    /**
     * 기기 상세로 가는 &lt;li&gt; 링크 목록을 만든다.
     *
     * @param base  상대경로 접두어 (홈은 "", category/ 안은 "../")
     * @param limit 0 이하면 전체, 그 외에는 앞에서 limit 개까지만
     */
    static String deviceLinks(List<BuildSite.Device> devices, String base, int limit) {
        StringBuilder sb = new StringBuilder();
        int count = 0;
        for (BuildSite.Device d : devices) {
            if (limit > 0 && count >= limit) {
                break;
            }
            sb.append("<li><a href=\"").append(base).append("device/").append(d.slug).append(".html\">")
              .append("<code class=\"mono\">").append(BuildSite.esc(d.identifier)).append("</code> ")
              .append(BuildSite.esc(d.name)).append("</a></li>\n");
            count++;
        }
        return sb.toString();
    }

    /**
     * 모든 페이지 푸터에 들어가는 카테고리 링크 모음.
     * 기기 상세 페이지 전부가 허브를 가리키게 되어 링크 그래프가 양방향으로 닫힌다.
     */
    static String footerNav(String base) {
        StringBuilder sb = new StringBuilder();
        for (String category : BuildSite.CATEGORIES) {
            sb.append("<a href=\"").append(href(base, category)).append("\">")
              .append(BuildSite.esc(category)).append("</a>\n");
        }
        return sb.toString();
    }

    /**
     * 홈에 넣을 카테고리 섹션들. 카테고리마다 HOME_PREVIEW 개(0이면 전체)를 링크로 노출한다.
     * 전체를 나열하더라도 허브 링크는 함께 남긴다 — 허브 자체가 색인 대상이고,
     * 기기 상세의 푸터·breadcrumb 역링크가 향하는 목적지이기 때문이다.
     */
    static String homeSections(Map<String, List<BuildSite.Device>> byCategory, String introduction) {
        StringBuilder sb = new StringBuilder();
        // id=directory: search.js 가 검색 중에만 숨긴다. 검색어가 비면 이 정적 목록이 기본 화면이며,
        // 크롤러가 JS 없이 받는 화면과 사용자가 처음 보는 화면이 같아진다.
        sb.append("<div id=\"directory\" class=\"device-directory\">\n");
        sb.append(introduction);
        int index = 0;
        for (Map.Entry<String, List<BuildSite.Device>> e : byCategory.entrySet()) {
            String category = BuildSite.esc(e.getKey());
            List<BuildSite.Device> list = e.getValue();
            String hubHref = href("", e.getKey());
            sb.append("<section class=\"home-category\">\n")
              .append("  <h2><a href=\"").append(hubHref).append("\">").append(category)
              .append("</a> <span class=\"muted\">").append(list.size()).append("종</span></h2>\n")
              .append("  <ul class=\"related-list device-index\">\n")
              .append(deviceLinks(list, "", HOME_PREVIEW))
              .append("  </ul>\n")
              .append("  <p class=\"more\"><a href=\"").append(hubHref).append("\">")
              .append(category)
              // 홈이 이미 전체를 나열한 경우 "전체 N종 보기"는 어긋난 안내가 된다.
              .append(HOME_PREVIEW > 0 ? " 전체 " + list.size() + "종 보기 →" : " 목록 페이지 →")
              .append("</a></p>\n")
              .append("</section>\n");
            // 목록이 긴 앞쪽 두 카테고리(iPhone·iPad) 뒤에 광고를 한 개씩 둔다.
            if (index == 0) {
                sb.append(Ads.adSlotHtml(1));
            } else if (index == 1) {
                sb.append(Ads.coupangHtml());
            }
            index++;
        }
        sb.append("</div>\n");
        return sb.toString();
    }

    /** 이 개수 이상이면 허브 목록을 가운데에서 끊어 광고를 넣는다. */
    static final int MID_AD_MIN_ITEMS = 30;

    /** 긴 목록에서 절반을 넘기는 묶음 뒤에만 광고 1개를 돌려준다. shown 은 앞 묶음까지 나온 기기 수다. */
    private static String midAd(int total, int shown, int added) {
        boolean crossesHalf = shown < total / 2 && shown + added >= total / 2;
        return total >= MID_AD_MIN_ITEMS && crossesHalf ? Ads.adSlotHtml(1) : "";
    }

    /**
     * 허브의 기기 목록을 식별자 계열(iPhone15,x 등)별 소제목으로 나눈다.
     * 링크만 나열한 허브가 "크롤링됨 - 색인 생성되지 않음" 판정을 받아(2026-11 GSC, ipad.html),
     * 계열마다 어떤 기종이 묶이는지를 문장으로 보여 줘 페이지 고유 내용을 늘린다.
     * 긴 목록(MID_AD_MIN_ITEMS 이상)은 절반을 넘긴 계열 뒤에 애드핏 1번을 한 번 둔다.
     */
    static String familySections(List<BuildSite.Device> list) {
        Map<String, List<BuildSite.Device>> families = new LinkedHashMap<>();
        for (BuildSite.Device d : list) {
            families.computeIfAbsent(d.familyKey, k -> new ArrayList<>()).add(d);
        }
        StringBuilder sb = new StringBuilder();
        int shown = 0;
        for (Map.Entry<String, List<BuildSite.Device>> f : families.entrySet()) {
            List<BuildSite.Device> members = f.getValue();
            String key = BuildSite.esc(f.getKey());
            List<String> names = new ArrayList<>();
            for (BuildSite.Device d : members) {
                if (!names.contains(d.name)) {
                    names.add(d.name);
                }
            }
            sb.append("<section class=\"family\">\n")
              .append("  <h2>").append(key).append(members.size() > 1 ? ",x" : "").append(" 계열</h2>\n")
              .append("  <p class=\"muted\">식별자 ").append(members.size()).append("개 — ")
              .append(BuildSite.esc(String.join(", ", names))).append("</p>\n")
              .append("  <ul class=\"related-list device-index\">\n")
              .append(deviceLinks(members, "../", 0))
              .append("  </ul>\n</section>\n");
            sb.append(midAd(list.size(), shown, members.size()));
            shown += members.size();
        }
        return sb.toString();
    }

    /** Mac 허브의 제품군. 이 순서로 보여 준다. */
    static final List<String> MAC_LINES = List.of("MacBook Pro", "MacBook Air", "MacBook Neo", "MacBook",
            "iMac", "Mac mini", "Mac Studio", "Mac Pro");

    /** 어느 제품군에도 맞지 않는 Mac 이 조용히 빠지지 않게 담는 묶음. */
    static final String MAC_OTHER = "기타";

    /** 기종명("MacBook Pro (14-inch, 2021)")이 속한 제품군. iMac Pro 는 iMac 으로 묶는다. */
    static String macLineOf(String name) {
        String head = name.startsWith("iMac Pro (") ? "iMac (" : name;
        for (String line : MAC_LINES) {
            if (head.startsWith(line + " (")) {
                return line;
            }
        }
        return MAC_OTHER;
    }

    /**
     * Mac 허브의 목록. Mac 은 "Mac14,2" 만으로는 제품군을 알 수 없어 계열 대신 제품군으로 묶고 앞에 목차를 둔다.
     * 긴 목록(MID_AD_MIN_ITEMS 이상)은 절반을 넘긴 제품군 뒤에 애드핏 1번을 한 번 둔다.
     */
    static String macLineSections(List<BuildSite.Device> list) {
        Map<String, List<BuildSite.Device>> lines = new LinkedHashMap<>();
        MAC_LINES.forEach(line -> lines.put(line, new ArrayList<>()));
        lines.put(MAC_OTHER, new ArrayList<>());
        list.forEach(d -> lines.get(macLineOf(d.name)).add(d));
        lines.values().removeIf(List::isEmpty);

        StringBuilder toc = new StringBuilder("<nav class=\"line-nav\" aria-label=\"Mac 제품군\">\n");
        StringBuilder sb = new StringBuilder();
        int shown = 0;
        for (Map.Entry<String, List<BuildSite.Device>> e : lines.entrySet()) {
            String line = e.getKey();
            String id = line.equals(MAC_OTHER) ? "mac-other" : line.toLowerCase().replace(' ', '-');
            List<BuildSite.Device> members = e.getValue();
            toc.append("  <a href=\"#").append(id).append("\">").append(line).append("</a>\n");
            sb.append("<section class=\"mac-line\" id=\"").append(id).append("\">\n")
              .append("  <h2>").append(line).append(" <span class=\"muted\">").append(members.size())
              .append("종</span></h2>\n")
              .append("  <ul class=\"related-list device-index\">\n")
              .append(deviceLinks(members, "../", 0))
              .append("  </ul>\n</section>\n");
            sb.append(midAd(list.size(), shown, members.size()));
            shown += members.size();
        }
        return toc.append("</nav>\n").append(sb).toString();
    }

    /** content/hub-{slug}.html 의 카테고리 소개문. 파일이 없으면 빈 문자열. */
    static String introduction(String category) throws IOException {
        Path file = BuildSite.CONTENT.resolve("hub-" + slugOf(category) + ".html");
        return Files.exists(file) ? Files.readString(file, StandardCharsets.UTF_8) : "";
    }

    /** 카테고리 허브 페이지를 카테고리 수만큼 생성한다. */
    static void generate(Map<String, List<BuildSite.Device>> byCategory, String layout)
            throws IOException {
        Path dir = BuildSite.DIST.resolve("category");
        Files.createDirectories(dir);
        for (Map.Entry<String, List<BuildSite.Device>> e : byCategory.entrySet()) {
            Files.write(dir.resolve(slugOf(e.getKey()) + ".html"),
                    hubHtml(e.getKey(), e.getValue(), layout).getBytes(StandardCharsets.UTF_8));
        }
    }

    /** 카테고리 허브 페이지 1개의 HTML. */
    static String hubHtml(String key, List<BuildSite.Device> list, String layout) throws IOException {
        String category = BuildSite.esc(key);
        String canonical = BuildSite.SITE_URL + "/category/" + slugOf(key) + ".html";

        boolean mac = key.equals("Mac");
        // Mac 허브는 "맥북 모델명"으로 찾는 사람에게 닿도록 문구를 따로 둔다.
        String heading = mac ? "맥북, 맥 모델명과 식별자 전체 목록" : key + " 기기 식별자 전체 목록";
        String lead = mac
                ? "맥북 프로, 맥북 에어, 아이맥 등 맥 " + list.size()
                  + "종의 모델명과 모델 식별자를 제품군별로 정리했습니다. 항목을 누르면 상세 정보로 이동합니다."
                : category + " 계열 " + list.size()
                  + "종의 애플 모델 식별자와 기종명입니다. 항목을 누르면 상세 정보로 이동합니다.";
        String desc = mac
                ? "맥북 프로, 맥북 에어, 아이맥, 맥 미니 등 맥 " + list.size() + "종의 모델명과 식별자를 제품군별로 정리한 목록입니다."
                : key + " 계열 애플 모델 식별자 " + list.size() + "종을 기종명과 함께 정리한 목록입니다.";

        String main =
                "<nav class=\"breadcrumb\" aria-label=\"위치\">\n"
              + "  <a href=\"../index.html\">홈</a>\n"
              + "  <span class=\"sep\">›</span>\n"
              + "  <span>" + category + "</span>\n"
              + "</nav>\n"
              + "<h1>" + BuildSite.esc(heading) + "</h1>\n"
              + "<p class=\"lead\">" + lead + "</p>\n"
              + introduction(key)
              + (mac ? macLineSections(list) : familySections(list))
              + Ads.coupangHtml()
              + Ads.adSlotHtml(2)
              + SeoMarkup.script(SeoMarkup.breadcrumb(
                      new String[]{"홈", BuildSite.SITE_URL + "/"},
                      new String[]{key, canonical}));

        String title = heading + " (" + list.size() + "종) | " + BuildSite.SITE_NAME;
        return BuildSite.renderLayout(layout, "../", title, desc, canonical, main, "");
    }

    /** sitemap 에 넣을 허브 URL 목록. */
    static List<String> sitemapUrls(Map<String, List<BuildSite.Device>> byCategory) {
        List<String> urls = new ArrayList<>();
        for (String category : byCategory.keySet()) {
            urls.add(BuildSite.SITE_URL + "/category/" + slugOf(category) + ".html");
        }
        return urls;
    }
}
