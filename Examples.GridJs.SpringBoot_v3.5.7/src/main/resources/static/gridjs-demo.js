// src/main/resources/static/gridjs-demo.js
/**
 * GridJs Demo – client side logic.
 * Loads a workbook from the server, displays it, and enables server‑side updates.
 */
// will hold the x_spreadsheet instance
let xs; 
$(function () {
    // -------------------------------------------------------------
    // 1. Define URLs used by the demo
    // -------------------------------------------------------------
    const queryJsonUrl = "/GridJs/DetailStreamJsonWithUid";
    const updateUrl = "/GridJs/UpdateCell";
    const fileDownloadUrl = "/GridJs/Download";
    const oleDownloadUrl = "/GridJs/Ole";
    const imageUrl = "/GridJs/ImageUrl";
    const imageUploadUrl1 = "/GridJs/AddImage";
    const imageUploadUrl2 = "/GridJs/AddImageByURL";
    const imageCopyUrl = "/GridJs/CopyImage";
    // -------------------------------------------------------------
    // 2. Global GridJs instance placeholder
    // -------------------------------------------------------------
    
    // -------------------------------------------------------------
    // 3. Helper to generate a UUID (used as unique session id)
    // -------------------------------------------------------------
    function generateUUID() {
        // RFC4122 version 4 compliant UUID
        return ([1e7]+-1e3+-4e3+-8e3+-1e11).replace(/[018]/g, c =>
            (c ^ crypto.getRandomValues(new Uint8Array(1))[0] & 15 >> c / 4).toString(16)
        );
    }
    // -------------------------------------------------------------
    // 4. Load Spreadsheet button click handler (also used by /GridJs/Uidtml redirect)
    // -------------------------------------------------------------
    function getQueryVariable(variable) {
        const query = window.location.search.substring(1);
        const vars = query.split('&');
        for (let i = 0; i < vars.length; i++) {
            const pair = vars[i].split('=');
            if (pair[0] == variable) return decodeURIComponent(pair[1]);
        }
        return null;
    }
    function loadSpreadsheet() {
		$("#loadbtndiv").hide(); 
        const filename = $("#filename").val().trim();
        if (!filename) {
            alert("Please enter a file name.");
            return;
        }
        // /GridJs/Uidtml passes a deterministic uid so SSRM registrations match;
        // the plain Load button generates a fresh one per session.
        const uid = getQueryVariable("uid") || generateUUID();
        // Build request URL with query parameters
        const requestUrl = `${queryJsonUrl}?filename=${encodeURIComponent(filename)}&uid=${uid}&locale=en`;
        // ---------------------------------------------------------
        // 5. AJAX request to obtain the JSON envelope of the workbook
        // ---------------------------------------------------------
        $.ajax({
            url: requestUrl,
            method: "GET",
            dataType: "text", // server returns gzip encoded JSON, decoded by the browser
            success: function (responseJsonString) {
                const jsondata = JSON.parse(responseJsonString);
                const option = {
                    updateMode: 'server',
                    updateUrl: updateUrl,
                    local: 'en', // UI language
                    // Demo route is /GridJs, so override the client defaults (/GridJs2/...).
                    ssrm: {
                        initUrl: '/GridJs/SsrmInit',
                        blockUrl: '/GridJs/SsrmBlock',
                        bundleUrl: '/GridJs/SsrmBundle',
                        statusUrl: '/GridJs/SsrmGenerationStatus',
                        searchUrl: '/GridJs/SsrmSearch',
                    }
                };
                loadWithOption(jsondata, option, uid);
            },
            error: function (xhr, status, err) {
                console.error("Failed to load spreadsheet:", err);
                alert("Error loading file: " + err);
            }
        });
    }
    $("#loadBtn").on("click", loadSpreadsheet);
    // Auto-load when arriving from /GridJs/Uidtml
    const autoFile = getQueryVariable("file");
    if (autoFile) {
        $("#filename").val(autoFile);
        loadSpreadsheet();
    }
    // -------------------------------------------------------------
    // 6. Function that creates the GridJs UI and binds all URLs
    // -------------------------------------------------------------
    function loadWithOption(jsondata, option, uniqueId) {
        // Clear any previous instance
        $('#gridjs-demo-uid').empty();
        // Pass the whole envelope so SSRM sheets keep their ssrm markers
        // and the embedded init payload (uniqueid/actname/data[]).
        const filename = jsondata.filename;
        const activeSheetName = jsondata.actname;
        // Initialise the GridJs UI
        xs = x_spreadsheet('#gridjs-demo-uid', option)
            .loadData(jsondata, activeSheetName)
            .updateCellError((msg) => console.error(msg));
        // Hide sheet tabs if server says not to show them
        if (!jsondata.showtabs) {
            xs.bottombar.hide();
        }
        // Associate the unique identifier and file name
        xs.setUniqueId(uniqueId);
        xs.setFileName(filename);
        // ---------------------------------------------------------
        // Set the active  cell (fallback to  A1)
        // ---------------------------------------------------------
        if (xs.getActiveSheetName() == activeSheetName) {
            xs.setActiveCell(jsondata.actrow, jsondata.actcol);
        } else {
			//some times if the active sheet is invisible or chartworksheet ,just use the first worksheet
            // If the requested sheet is hidden or a chart sheet,it will set the first visilbe sheet , just set A1 as active sheet
           xs.setActiveCell(0, 0);
        }
        // ---------------------------------------------------------
        // Bind auxiliary URLs (image handling, OLE, file download, etc.)
        // ---------------------------------------------------------
        xs.setImageInfo(imageUrl, imageUploadUrl1, imageUploadUrl2, imageCopyUrl, true);
        xs.setFileDownloadInfo(fileDownloadUrl);
        xs.setOleDownloadInfo(oleDownloadUrl);
        xs.setOpenFileUrl("/"); // optional: opens home page
    }
});