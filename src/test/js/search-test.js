// 검색 동작 검증: 진짜 static/search.js 를 최소 DOM 대역에서 ?q= 경로로 실행한다. Node 표준 모듈만 쓴다.
// 기기 자료는 고정 사본(devices-fixture.json)이다. 원본에 기기가 늘거나 이름이 바뀌어도 주간 동기화가 여기서 멈추지 않는다.
'use strict';

var assert = require('assert');
var fs = require('fs');
var path = require('path');
var vm = require('vm');

var searchJs = fs.readFileSync(path.join(__dirname, '..', '..', '..', 'static', 'search.js'), 'utf8');
// 각 행은 [식별자, 기종명, 한글 표기]
var FIXTURE = JSON.parse(fs.readFileSync(path.join(__dirname, 'devices-fixture.json'), 'utf8'));

// 주소의 ?q= 로 들어온 화면. query 가 null 이면 검색어 없이 처음 연 화면이다.
function open(query) {
  var elements = {
    q: { value: '', addEventListener: function () {} },
    results: { innerHTML: '' },
    directory: { hidden: false }
  };
  vm.runInNewContext(searchJs, {
    window: {
      DEVICES: FIXTURE.map(function (r) { return { i: r[0], n: r[1], k: r[2], s: r[0].toLowerCase().replace(',', '-'), c: '' }; }),
      location: { search: query === null ? '' : '?q=' + encodeURIComponent(query) }
    },
    document: { getElementById: function (id) { return elements[id]; } },
    URLSearchParams: URLSearchParams
  });
  return elements;
}

// 검색 결과 카드의 식별자. search.js 는 ?q= 검색 중의 예외를 삼키므로, 0건은 안내 문구까지 확인한다.
function find(query) {
  var page = open(query);
  var html = page.results.innerHTML;
  var found = Array.from(html.matchAll(/<span class="id">([^<]*)<\/span>/g), function (m) { return m[1]; });
  assert.ok(found.length > 0 || html.indexOf('<p class="empty">') === 0, '검색이 실행되지 않음: ' + query);
  assert.strictEqual(page.directory.hidden, true, '검색 중에는 정적 목록을 숨긴다: ' + query);
  return found.sort();
}

var CASES = [
  // 공백만 뗀 비교. 결과가 있으면 그것만 보여 준다("iphone 12" 에 iPhone1,2 가 끼지 않는다).
  ['iPhone15,2', ['iPhone15,2']],
  ['iphone 12', ['iPhone12,1', 'iPhone12,3', 'iPhone12,5', 'iPhone12,8', 'iPhone13,1', 'iPhone13,2', 'iPhone13,3', 'iPhone13,4']],
  ['iPad Pro 13-inch (M4) (Wi-Fi)', ['iPad16,5']],
  ['맥북 네오', ['Mac17,5']],
  ['아이폰 SE 2세대', ['iPhone12,8']],
  ['아이패드 5세대', ['iPad6,11', 'iPad6,12']],
  ['아이패드 11세대', ['iPad15,7', 'iPad15,8']],
  ['애플워치 SE 2세대', ['Watch6,10', 'Watch6,11', 'Watch6,12', 'Watch6,13']],
  // 달리 적는 표기
  ['iphone 6+', ['iPhone7,1']],
  ['아이폰 6+', ['iPhone7,1']],
  ['아이패드 6th Gen', ['iPad7,5', 'iPad7,6']],
  ['아이패드 에어 2 (WiFi)', ['iPad5,3']],
  // 쉼표 없는 식별자. 기종명의 숫자와 섞이지 않는다.
  ['iphone 19 7', ['iPhone19,7']],
  ['iphone19.7', ['iPhone19,7']],
  ['iphone9 3', ['iPhone9,3']],
  ['ipad 2 5', ['iPad2,5']],
  ['ipad 13 5', ['iPad13,5']],
  ['mac 16 5', ['Mac16,5']],
  // 떨어진 단어
  ['2011 macbook pro', ['MacBookPro8,1', 'MacBookPro8,2', 'MacBookPro8,3']],
  ['맥북 에어 m2', ['Mac14,2', 'Mac14,15']],
  ['맥북 (m2)', ['Mac14,2', 'Mac14,7', 'Mac14,15']],
  ['맥북 air 11', ['MacBookAir3,1', 'MacBookAir4,1', 'MacBookAir5,1', 'MacBookAir6,1', 'MacBookAir7,1']],
  ['맥북에어 15인치', ['Mac14,15', 'Mac15,13', 'Mac16,13', 'Mac17,4']],
  ['아이패드 에어 M4', ['iPad16,8', 'iPad16,9', 'iPad16,10', 'iPad16,11']],
  ['애플워치 시리즈 11 셀룰러', ['Watch7,19', 'Watch7,20']],
  ['애플워치 SE 44mm', ['Watch5,10', 'Watch5,12', 'Watch6,11', 'Watch6,13', 'Watch7,14', 'Watch7,16']],
  ['아이패드 에어 12.9', []],
  ['아이패드 (12.9) 6세대', ['iPad14,5', 'iPad14,6']],
  // 숫자는 칩 번호와, "맥" 은 "맥북"이나 "맥스"와 맞지 않는다.
  ['아이패드 에어 2 와이파이', ['iPad5,3']],
  ['맥 프로 11', []],
  ['맥 프로 2019', ['MacPro7,1']],
  // 칩의 Pro 는 제품명이 아니다. 칩으로 찾을 때는 "M5 Pro" 를 구분한다.
  ['아이패드 프로 7세대', []],
  ['macbook pro 2026', []],
  ['아이패드 m4 프로', ['iPad16,3', 'iPad16,4', 'iPad16,5', 'iPad16,6']],
  ['맥 미니 m5 프로', ['Mac17,16']],
  ['아이패드 a17 프로', ['iPad16,1', 'iPad16,2']],
  ['14인치 맥북 프로 m5 프로', ['Mac17,7', 'Mac17,9', 'Mac17,11', 'Mac17,13']],
  // 0건
  ['갤럭시 s25', []],
  ['맥북 프로 99인치', []],
  ['()', []]
];

CASES.forEach(function (c) {
  assert.deepStrictEqual(find(c[0]), c[1].slice().sort(), '검색어: ' + c[0]);
});

// 처음 연 화면과 빈 검색어는 아무것도 그리지 않고 정적 목록을 그대로 둔다.
[null, '   '].forEach(function (query) {
  var page = open(query);
  assert.strictEqual(page.results.innerHTML, '');
  assert.strictEqual(page.directory.hidden, false);
});

console.log('검색 동작 검증 통과 (' + CASES.length + '개 검색어)');
