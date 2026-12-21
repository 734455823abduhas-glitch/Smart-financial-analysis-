(function () {
  "use strict";

  // Defense-in-depth origin check: refuse to initialize outside the approved local origin.
  var ALLOWED_ORIGIN = "https://appassets.androidplatform.net";
  if (window.location.origin !== ALLOWED_ORIGIN ||
      !window.location.pathname.startsWith("/assets/www/")) {
    return;
  }

  if (window.__BM_ANDROID_BRIDGE_INSTALLED__) {
    return;
  }
  window.__BM_ANDROID_BRIDGE_INSTALLED__ = true;

  // 1. Clean mobile-first RTL CSS overlay (keeps all original financial calculations untouched).
  var style = document.createElement("style");
  style.id = "bm-android-mobile-overrides";
  style.textContent = [
    ".sidebar, .topbar, .menu-btn, .footer, #watermark { display: none !important; }",
    ".main { margin-inline-start: 0 !important; width: 100% !important; }",
    ".content { padding: 12px 12px 24px 12px !important; }",
    "body { background: #F4F7FA !important; font-family: 'IBM Plex Sans Arabic', 'IBM Plex Sans', system-ui, sans-serif !important; }",
    ".card { border-radius: 14px !important; border-color: #DCE5EE !important; box-shadow: 0 2px 10px -6px rgba(11,58,97,0.16) !important; margin-bottom: 12px !important; }",
    ".card-h { padding: 12px 14px !important; flex-wrap: wrap !important; gap: 6px !important; }",
    ".card-h h3 { font-size: 13.5px !important; }",
    ".card-b { padding: 12px 14px !important; }",
    ".kpi-grid { grid-template-columns: repeat(2, minmax(0, 1fr)) !important; gap: 10px !important; margin-bottom: 12px !important; }",
    "@media(max-width: 380px) { .kpi-grid { grid-template-columns: 1fr !important; } }",
    ".kpi { border-radius: 12px !important; padding: 11px 12px !important; }",
    ".kpi .k-v { font-size: 17px !important; }",
    ".grid.g2, .grid.g3, .grid.g4 { grid-template-columns: 1fr !important; gap: 10px !important; }",
    ".chart-box { height: 240px !important; }",
    ".chart-box.sm { height: 210px !important; }",
    ".tbl-wrap { max-height: 460px !important; -webkit-overflow-scrolling: touch !important; }",
    "table { font-size: 12.2px !important; }",
    "th, td { padding: 7px 9px !important; }",
    ".btn { min-height: 44px !important; padding: 8px 14px !important; border-radius: 10px !important; }",
    ".toast { inset-block-end: 14px !important; inset-inline-end: 12px !important; inset-inline-start: 12px !important; max-width: none !important; text-align: center !important; }",
    ".modal .box { max-width: 96vw !important; max-height: 90vh !important; border-radius: 16px !important; }",
    ".bm-tb-search { width: 100%; border: 1px solid #CFDCE8; border-radius: 10px; padding: 10px 12px; font-size: 13px; background: #fff; margin-bottom: 10px; }",
    ".bm-check-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(92px, 1fr)); gap: 6px; }",
    ".bm-check-pill { border-radius: 8px; padding: 6px 8px; font-size: 11px; text-align: center; border: 1px solid #DFE6ED; background: #F8FAFC; }",
    ".bm-check-pill.ok { background: #E8F8E9; color: #1F6B25; border-color: #BFE6BF; }",
    ".bm-check-pill.bad { background: #FBEBE9; color: #8C2A1F; border-color: #F0B9B3; }",
    "@media print { .card { break-inside: avoid !important; } .tbl-wrap { max-height: none !important; overflow: visible !important; } }"
  ].join("\n");
  document.head.appendChild(style);

  // 2. Helper to safely call native BMAndroid interface only on the allowed origin.
  function native() {
    if (window.location.origin !== ALLOWED_ORIGIN) return null;
    return window.BMAndroid || null;
  }

  function bytesToBase64(uint8) {
    var chunkSize = 0x8000;
    var parts = [];
    for (var i = 0; i < uint8.length; i += chunkSize) {
      var sub = uint8.subarray(i, i + chunkSize);
      parts.push(String.fromCharCode.apply(null, sub));
    }
    return btoa(parts.join(""));
  }

  // 3. Read-only Trial Balance page wrapper using the untouched engine data (CO().tb & ledgerChecks).
  function pageTrialBalanceBridge() {
    var co = CO();
    var rows = Array.isArray(co.tb) ? co.tb : [];
    var checks = typeof ledgerChecks === "function" ? ledgerChecks(co) : { cy: [] };
    var cyCheck = checks.cy || [];
    var totalOpenDr = 0, totalOpenCr = 0, totalDr = 0, totalCr = 0, totalCloseDr = 0, totalCloseCr = 0;
    for (var i = 0; i < rows.length; i++) {
      totalOpenDr += rows[i].openDr || 0;
      totalOpenCr += rows[i].openCr || 0;
      totalDr += rows[i].dr || 0;
      totalCr += rows[i].cr || 0;
      totalCloseDr += rows[i].closeDr || 0;
      totalCloseCr += rows[i].closeCr || 0;
    }
    var diffClose = totalCloseDr - totalCloseCr;
    var balanced = Math.abs(diffClose) < 1;

    var pillsHtml = cyCheck.map(function (val, idx) {
      var label = idx === 0 ? "افتتاحي" : (MONTHS[idx - 1] ? MONTHS[idx - 1][1] : ("ش" + idx));
      var ok = Math.abs(val) < 1;
      return '<div class="bm-check-pill ' + (ok ? "ok" : "bad") + '"><div><b>' + esc(label) + '</b></div><div>' +
        (ok ? "متوازن ✔" : fmt(val)) + '</div></div>';
    }).join("");

    var tableRowsHtml = rows.slice(0, 500).map(function (r) {
      var accName = isAr() ? (r.name && r.name.ar ? r.name.ar : (r.name && r.name.en ? r.name.en : r.code)) :
        (r.name && r.name.en ? r.name.en : r.code);
      return '<tr data-q="' + esc((String(r.code) + " " + accName + " " + (r.section || "")).toLowerCase()) + '">' +
        '<td><b>' + esc(r.code) + '</b></td>' +
        '<td>' + esc(accName) + '<div class="small muted">' + esc(r.sub || r.section || "") + '</div></td>' +
        '<td class="num">' + fmt(r.dr || 0) + '</td>' +
        '<td class="num">' + fmt(r.cr || 0) + '</td>' +
        '<td class="num">' + fmt(r.closeDr || 0) + '</td>' +
        '<td class="num">' + fmt(r.closeCr || 0) + '</td>' +
        '</tr>';
    }).join("");

    var summaryNote = balanced
      ? '<div class="note ok" style="margin-bottom:12px">✔ ميزان المراجعة متوازن (فرق الإغلاق: ' + money(diffClose) + ')</div>'
      : '<div class="note bad" style="margin-bottom:12px">✖ فرق في توازن ميزان المراجعة: ' + money(diffClose) + '</div>';

    var kpiHtml =
      '<div class="kpi-grid">' +
        '<div class="kpi"><div class="k-t">إجمالي الحسابات</div><div class="k-v">' + fmt(rows.length) + '</div></div>' +
        '<div class="kpi"><div class="k-t">حركة مدينة</div><div class="k-v">' + short(totalDr) + '</div></div>' +
        '<div class="kpi"><div class="k-t">حركة دائنة</div><div class="k-v">' + short(totalCr) + '</div></div>' +
        '<div class="kpi"><div class="k-t">إغلاق مدين / دائن</div><div class="k-v" style="font-size:14px !important">' + short(totalCloseDr) + ' / ' + short(totalCloseCr) + '</div></div>' +
      '</div>';

    var checkCard = cyCheck.length
      ? card("فحص التوازن الشهري (السنة الحالية)", esc(L(co.name)), '<div class="bm-check-grid">' + pillsHtml + '</div>')
      : "";

    var filterHtml = '<input id="bmTbSearch" class="bm-tb-search" type="search" placeholder="ابحث برقم الحساب أو الاسم أو القسم…" />';
    var tableHtml =
      '<div class="tbl-wrap"><table id="bmTbTable"><thead><tr>' +
      '<th>الكود</th><th>الحساب</th><th class="num">حركة مدين</th><th class="num">حركة دائن</th>' +
      '<th class="num">إغلاق مدين</th><th class="num">إغلاق دائن</th>' +
      '</tr></thead><tbody>' + tableRowsHtml + '</tbody>' +
      '<tfoot><tr class="total"><td colspan="2">الإجمالي (' + fmt(rows.length) + ' حساب)</td>' +
      '<td class="num">' + fmt(totalDr) + '</td><td class="num">' + fmt(totalCr) + '</td>' +
      '<td class="num">' + fmt(totalCloseDr) + '</td><td class="num">' + fmt(totalCloseCr) + '</td>' +
      '</tr></tfoot></table></div>';

    var actionsHtml = '<button type="button" class="btn" onclick="exportFinancialData()">تصدير Excel</button>';
    var html = demoBanner(co) + summaryNote + kpiHtml + checkCard +
      card("ميزان المراجعة التفصيلي", rows.length > 500 ? "عرض أول 500 حساب" : esc(periodLabel()), filterHtml + tableHtml, actionsHtml);

    return {
      html: html,
      after: function () {
        var inp = document.getElementById("bmTbSearch");
        if (!inp) return;
        inp.addEventListener("input", function () {
          var q = inp.value.trim().toLowerCase();
          var trs = document.querySelectorAll("#bmTbTable tbody tr");
          for (var k = 0; k < trs.length; k++) {
            var ds = trs[k].getAttribute("data-q") || "";
            trs[k].style.display = (!q || ds.indexOf(q) >= 0) ? "" : "none";
          }
        });
      }
    };
  }

  // 4. Management commentary wrapper calling the original untouched commentary engine.
  function pageCommentaryBridge() {
    var set = getSet();
    var points = localCommentary(set);
    var html = demoBanner(set.co) +
      card(
        "التعليق الإداري الآلي",
        esc(L(set.co.name)) + " · " + esc(periodLabel()),
        commentaryBlock(set, points) +
        '<div class="row" style="margin-top:12px">' +
        '<button type="button" class="btn primary" onclick="exportPDF([S.page])">تصدير PDF</button>' +
        '<button type="button" class="btn" onclick="BMHost.printCurrent()">طباعة</button>' +
        '</div>'
      );
    return {
      html: html,
      after: function () {
        if (typeof aiCommentary === "function" && typeof CFG !== "undefined" && CFG.aiEnabled && CFG.aiEndpoint) {
          aiCommentary(set).then(function (aiPts) {
            if (aiPts && aiPts.length) {
              var host = document.getElementById("pg-commentary");
              if (host) {
                var blk = host.querySelector(".ai-block");
                if (blk) blk.outerHTML = commentaryBlock(set, aiPts);
              }
            }
          });
        }
      }
    };
  }

  // Register bridge-only wrapper routes without touching index.html on disk.
  if (typeof PAGES === "object" && PAGES) {
    PAGES.trialbalance = pageTrialBalanceBridge;
    PAGES.commentary = pageCommentaryBridge;
  }

  // 5. Hook window.print, XLSX.writeFile, and jsPDF save to native Android flows.
  window.print = function () {
    var br = native();
    if (br && typeof br.requestPrint === "function") {
      br.requestPrint(String(document.title || "BM_Financial_Report"));
    }
  };

  function hookXlsx() {
    if (typeof XLSX === "undefined" || XLSX.__bmHooked) return;
    var origWriteFile = XLSX.writeFile;
    XLSX.writeFile = function (wb, fileName, opts) {
      var br = native();
      if (!br || typeof br.onExportFile !== "function") {
        return origWriteFile.call(XLSX, wb, fileName, opts);
      }
      try {
        var safeOpts = Object.assign({}, opts || {}, { bookType: (opts && opts.bookType) || "xlsx", type: "array" });
        var out = XLSX.write(wb, safeOpts);
        var u8 = out instanceof Uint8Array ? out : new Uint8Array(out);
        var mime = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
        br.onExportFile(String(fileName || "BM_Export.xlsx"), mime, bytesToBase64(u8));
      } catch (e) {
        if (typeof br.onError === "function") {
          br.onError("تعذر تصدير Excel: " + (e && e.message ? e.message : String(e)));
        }
      }
    };
    XLSX.__bmHooked = true;
  }

  function hookJsPdf() {
    if (!window.jspdf || !window.jspdf.jsPDF) return;
    var proto = window.jspdf.jsPDF.prototype;
    if (!proto || proto.__bmHooked) return;
    var origSave = proto.save;
    proto.save = function (fileName, opts) {
      var br = native();
      if (!br || typeof br.onExportFile !== "function") {
        return origSave.call(this, fileName, opts);
      }
      try {
        var ab = this.output("arraybuffer");
        var u8 = new Uint8Array(ab);
        var finalName = String(fileName || "BM_Report.pdf");
        if (!finalName.toLowerCase().endsWith(".pdf")) finalName += ".pdf";
        br.onExportFile(finalName, "application/pdf", bytesToBase64(u8));
      } catch (e) {
        if (typeof br.onError === "function") {
          br.onError("تعذر تصدير PDF: " + (e && e.message ? e.message : String(e)));
        }
      }
    };
    proto.__bmHooked = true;
  }

  // Retry hooking CDN scripts after load in case they finish loading asynchronously.
  hookXlsx();
  hookJsPdf();
  window.addEventListener("load", function () {
    hookXlsx();
    hookJsPdf();
  });
  var hookAttempts = 0;
  var hookTimer = setInterval(function () {
    hookXlsx();
    hookJsPdf();
    hookAttempts++;
    if (hookAttempts > 20 || (window.XLSX && XLSX.__bmHooked && window.jspdf && window.jspdf.jsPDF && window.jspdf.jsPDF.prototype.__bmHooked)) {
      clearInterval(hookTimer);
    }
  }, 500);

  // 6. State sync back to Jetpack Compose shell.
  function syncState() {
    var br = native();
    if (!br || typeof br.onStateChanged !== "function" || typeof S === "undefined" || !S.companies || !S.companies.length) {
      return;
    }
    var activeCo = CO();
    var payload = {
      page: S.page || "dashboard",
      companyId: S.companyId || "",
      companyName: activeCo ? L(activeCo.name) : "",
      isDemo: activeCo ? !!activeCo.demo : true,
      currency: S.currency || "SAR",
      compare: S.compare || "budget",
      periodType: S.periodType || "year",
      periodValue: S.periodValue || 0,
      periodLabel: typeof periodLabel === "function" ? periodLabel() : "",
      companies: S.companies.map(function (c) {
        return {
          id: c.id,
          name: (c.name && (c.name.ar || c.name.en)) || c.id,
          industry: c.industry || "trading",
          currency: c.currency || "SAR",
          demo: !!c.demo
        };
      }),
      currencies: typeof CURRENCIES === "object" ? Object.keys(CURRENCIES) : ["SAR", "EGP", "USD", "EUR", "AED"],
      hasXlsx: typeof XLSX !== "undefined",
      hasCharts: typeof Chart !== "undefined",
      hasPdf: !!(window.jspdf && window.jspdf.jsPDF && typeof html2canvas !== "undefined")
    };
    try {
      br.onStateChanged(JSON.stringify(payload));
    } catch (_e) {
      // Ignore bridge error silently only if activity is tearing down.
    }
  }

  // Wrap render() so every internal engine update keeps the Compose header synced.
  if (typeof render === "function" && !render.__bmWrapped) {
    var origRender = render;
    window.render = function () {
      var res = origRender.apply(this, arguments);
      syncState();
      return res;
    };
    window.render.__bmWrapped = true;
  }

  // 7. Public host controller called from Kotlin.
  window.BMHost = {
    openPage: function (pageId, compareMode) {
      if (compareMode && typeof S !== "undefined") {
        S.compare = compareMode;
      }
      if (typeof go === "function") {
        go(pageId);
      }
      syncState();
    },
    setCompany: function (companyId) {
      if (typeof S === "undefined") return;
      S.companyId = companyId;
      var co = CO();
      if (co && co.currency) S.currency = co.currency;
      if (typeof fillSelectors === "function") fillSelectors();
      if (typeof render === "function") render();
    },
    setPeriod: function (periodType, periodValue) {
      if (typeof S === "undefined") return;
      S.periodType = periodType;
      S.periodValue = Number(periodValue) || 0;
      if (typeof fillPeriodValues === "function") fillPeriodValues();
      if (typeof render === "function") render();
    },
    setCompare: function (compareMode) {
      if (typeof S === "undefined") return;
      S.compare = compareMode;
      if (typeof fillSelectors === "function") fillSelectors();
      if (typeof render === "function") render();
    },
    setCurrency: function (currencyCode) {
      if (typeof S === "undefined") return;
      S.currency = currencyCode;
      if (typeof fillSelectors === "function") fillSelectors();
      if (typeof render === "function") render();
    },
    exportExcel: function () {
      hookXlsx();
      if (typeof exportFinancialData === "function") {
        exportFinancialData();
      }
    },
    downloadTemplate: function () {
      hookXlsx();
      if (typeof downloadFinancialTemplate === "function") {
        downloadFinancialTemplate();
      }
    },
    exportCurrentPdf: function () {
      hookJsPdf();
      if (typeof exportPDF === "function") {
        exportPDF([S.page]);
      }
    },
    printCurrent: function () {
      var br = native();
      if (br && typeof br.requestPrint === "function") {
        br.requestPrint("BM_" + (S.page || "report") + "_" + (S.currency || "SAR"));
      }
    },
    captureSnapshot: function () {
      var br = native();
      if (!br || typeof br.saveSnapshot !== "function") return;
      try {
        var snapshot = {
          version: 1,
          savedAt: new Date().toISOString(),
          companyId: S.companyId,
          currency: S.currency,
          lang: S.lang,
          periodType: S.periodType,
          periodValue: S.periodValue,
          compare: S.compare,
          benchmarks: S.benchmarks || {},
          companies: S.companies
        };
        var json = JSON.stringify(snapshot);
        br.saveSnapshot(json);
      } catch (e) {
        if (typeof br.onError === "function") {
          br.onError("تعذر تجهيز اللقطة المالية: " + (e && e.message ? e.message : String(e)));
        }
      }
    },
    restoreSnapshot: function (jsonString) {
      var br = native();
      try {
        var data = JSON.parse(jsonString);
        if (!data || !Array.isArray(data.companies) || !data.companies.length) {
          if (br && br.onError) br.onError("اللقطة المحفوظة لا تحتوي على شركات صالحة.");
          return false;
        }
        S.companies = data.companies;
        S.companyId = data.companyId || data.companies[0].id;
        S.currency = data.currency || S.currency;
        S.lang = "ar";
        S.periodType = data.periodType || "year";
        S.periodValue = Number(data.periodValue) || 0;
        S.compare = data.compare || "budget";
        S.benchmarks = data.benchmarks || {};
        if (typeof applyLang === "function") applyLang();
        if (typeof fillSelectors === "function") fillSelectors();
        if (typeof render === "function") render();
        if (br && br.onInfo) br.onInfo("تم استرجاع اللقطة المشفرة بنجاح.");
        return true;
      } catch (e) {
        if (br && br.onError) {
          br.onError("فشل قراءة بيانات اللقطة: " + (e && e.message ? e.message : String(e)));
        }
        return false;
      }
    },
    syncState: syncState
  };

  // Switch engine to Arabic RTL on launch and sync immediately.
  if (typeof S !== "undefined") {
    S.lang = "ar";
    S.protect = false; // Allow native Android scrolling, selection in inputs, and accessibility.
    if (typeof applyLang === "function") applyLang();
    if (typeof render === "function") render();
  }
  syncState();
})();
