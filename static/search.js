// WhatDevice 검색 — 바닐라 JS. data.js 의 window.DEVICES 를 식별자/기종명/한글명으로
// 양방향 실시간 필터링한다. 외부 라이브러리 없음.
(function () {
  var input = document.getElementById('q');
  var results = document.getElementById('results');
  // 정적으로 렌더된 카테고리 목록(BuildSite 가 생성). 검색 중에만 숨긴다.
  var directory = document.getElementById('directory');
  if (!input || !results || !window.DEVICES) return;

  var DEVICES = window.DEVICES;

  // 검색은 여러 단계다. 앞 단계에서 하나라도 찾으면 거기서 끝내고 뒤 단계를 섞지 않는다(아래 find).

  // 소문자 + 공백 제거. (iPhone15,2 / iphone 15,2 / 아이폰14프로)
  function norm(s) {
    return (s || '').toLowerCase().replace(/\s+/g, '');
  }

  // 사람이 달리 적는 표기를 데이터의 표기로 바꾼다. "iphone 6+" 는 "iphone 6 plus", "아이패드 6th Gen" 은 "아이패드 6세대"
  function rewrite(q) {
    var korean = /[가-힣]/.test(q);
    q = q.toLowerCase().replace(/wi-fi/g, 'wifi').replace(/(\d[a-z]?)\+/g, korean ? '$1 플러스' : '$1 plus');
    return korean
      ? q.replace(/(\d+)(?:st|nd|rd|th)\s*gen(?:eration)?/g, '$1세대').replace(/wifi/g, '와이파이')
      : q;
  }

  // 숫자 사이의 공백과 구두점을 쉼표로 본다. "iphone 19 7", "iphone19.7" 은 "iphone19,7"
  function asIdentifier(q) {
    return q.replace(/(\d)[\s\p{P}]+(?=\d)/gu, '$1,').replace(/[^\p{L}\p{N},]+/gu, '');
  }

  // 칩의 Pro, Max, Ultra 는 제품명이 아니다. "a17 pro" 를 "a17pro" 한 단어로 붙여 iPad Pro 와 구분한다.
  var CHIP = /\b([am]\d+) (pro|max|ultra|프로|맥스|울트라)/g;
  var WORD = /[am]\d+(?:pro|max|ultra|프로|맥스|울트라)|[a-z]+\d*|\d+(?:\.\d+)*|[^\s\p{P}\p{S}\da-z]+/gu;

  // 이름을 단어로 나눈다. 칩은 "m5" 로도 "m5pro" 로도 찾도록 둘 다 넣는다.
  function wordsOf(name) {
    return name.toLowerCase().replace(CHIP, '$1 $1$2').match(WORD) || [];
  }

  // 검색어는 공백과 구두점에서만 나눈다. "12.9" 같은 소수는 나누지 않는다.
  function termsOf(q) {
    return q.match(/(?:\d+(?:\.\d+)*|[^\s\p{P}\p{S}\d])+/gu) || [];
  }

  // term 이 이름의 온전한 단어 하나이거나, 이어진 단어를 붙인 것인지. "맥북프로" 는 "맥북 프로" 와 맞고 "맥" 은 "맥북" 과 맞지 않는다.
  function hasTerm(words, term) {
    return words.some(function (_, from) {
      for (var joined = '', i = from; i < words.length && joined.length < term.length; i++) joined += words[i];
      return joined === term;
    });
  }

  // 각 기기에 검색용 값을 미리 만들어 둔다.
  DEVICES.forEach(function (d) {
    d._h = norm(d.i) + '\u0001' + norm(d.n) + '\u0001' + norm(d.k);
    d._en = wordsOf(d.n);
    d._ko = wordsOf(d.k);
  });

  function byText(q) {
    var nq = norm(q);
    return function (d) { return d._h.indexOf(nq) !== -1; };
  }

  function byIdentifier(q) {
    var id = asIdentifier(q);
    return function (d) { return /\d,\d/.test(id) && norm(d.i).indexOf(id) !== -1; };
  }

  // 모든 단어가 기종명이나 한글명에 있어야 한다. 식별자는 보지 않는다.
  function byTerms(q) {
    var terms = termsOf(q);
    return function (d) {
      return terms.length > 0 && terms.every(function (t) { return hasTerm(d._en, t) || hasTerm(d._ko, t); });
    };
  }

  function find(q) {
    var alt = rewrite(q);
    var steps = [byText(q), byText(alt), byIdentifier(alt), byTerms(alt.replace(CHIP, '$1$2')), byTerms(alt)];
    for (var i = 0; i < steps.length; i++) {
      var found = DEVICES.filter(steps[i]);
      if (found.length > 0) return found;
    }
    return [];
  }

  function escapeHtml(s) {
    return (s || '').replace(/[&<>"]/g, function (c) {
      return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c];
    });
  }

  function card(d) {
    // .card-head: 식별자(좌) + 카테고리 배지(우) 한 줄 양쪽 정렬 wrapper
    return '<a class="card" href="device/' + encodeURIComponent(d.s) + '.html">'
      + '<span class="card-head">'
      +   '<span class="id">' + escapeHtml(d.i) + '</span>'
      +   '<span class="cat">' + escapeHtml(d.c) + '</span>'
      + '</span>'
      + '<span class="nm">' + escapeHtml(d.n) + '</span>'
      + '</a>';
  }

  function render(list) {
    if (list.length === 0) {
      results.innerHTML = '<p class="empty">검색 결과가 없습니다. 식별자(예: iPhone15,2)나 기종명(예: iPhone 14 Pro)으로 다시 검색해 보세요.</p>';
      return;
    }
    // 너무 많은 노드 생성을 막기 위해 최대 300개까지만 렌더(전체 기기는 400개가 넘어 넓은 검색어는 잘린다).
    var html = list.slice(0, 300).map(card).join('');
    results.innerHTML = html;
  }

  // 정적 카테고리 목록 표시/숨김. 검색 결과와 동시에 보이면 같은 링크가 두 번 나온다.
  function showDirectory(show) {
    if (directory) {
      directory.hidden = !show;
    }
  }

  function search(q) {
    if (norm(q) === '') {
      // 빈 검색어면 정적 카테고리 목록으로 되돌아간다.
      // 여기서 전체를 JS 로 다시 그리면 크롤러가 받는 HTML 과 화면이 어긋난다.
      results.innerHTML = '';
      showDirectory(true);
      return;
    }
    showDirectory(false);
    render(find(q));
  }

  // 입력 디바운스
  var timer = null;
  input.addEventListener('input', function () {
    clearTimeout(timer);
    var v = input.value;
    timer = setTimeout(function () { search(v); }, 80);
  });

  // 최초에는 아무것도 그리지 않는다 — 정적 카테고리 목록이 이미 화면에 있다.

  // URL ?q= 로 들어온 경우 자동 검색
  try {
    var params = new URLSearchParams(window.location.search);
    var pre = params.get('q');
    if (pre) { input.value = pre; search(pre); }
  } catch (e) { /* 무시 */ }
})();
