/* src/main/resources/static/gridjs-demo.js
   --------------------------------------------------------------
   Step-by-step script that:
   1. Generates a UUID for the session.
   2. Requests the workbook envelope from the server.
   3. Loads the envelope into GridJs Spreadsheet with the SSRM option block.
   4. Registers the image, download and lazy loading URLs before the data arrives.
   -------------------------------------------------------------- */

// Utility: generate a RFC4122 version-4 UUID
function generateUUID() {
    return ([1e7] + -1e3 + -4e3 + -8e3 + -1e11).replace(/[018]/g, c =>
        (c ^ crypto.getRandomValues(new Uint8Array(1))[0] & 15 >> c / 4).toString(16)
    );
}

// ----------------------------------------------------------------
// Configuration constants - match the routes defined in GridJsController
// ----------------------------------------------------------------
const queryJsonUrl = "/GridJs/LoadSpreadsheet";
const updateUrl = "/GridJs/UpdateCell";
const fileDownloadUrl = "/GridJs/Download";
const oleDownloadUrl = "/GridJs/Ole";
const imageUrl = "/GridJs/ImageUrl";
const imageUploadUrl1 = "/GridJs/AddImage";
const imageUploadUrl2 = "/GridJs/AddImageByURL";
const imageCopyUrl = "/GridJs/CopyImage";
const lazyLoadingUrl = "/GridJs/LazyLoadingStreamJson";
// ----------------------------------------------------------------
// SSRM endpoints - served by GridJsControllerBase, so no controller code
// is needed for them. They are reached through the same /GridJs base
// route as the actions above.
// ----------------------------------------------------------------
const ssrmInitUrl = "/GridJs/SsrmInit";
const ssrmBlockUrl = "/GridJs/SsrmBlock";
const ssrmStatusUrl = "/GridJs/SsrmGenerationStatus";
const ssrmSearchUrl = "/GridJs/SsrmSearch";
const ssrmBundleUrl = "/GridJs/SsrmBundle";
// Committed sample, unpacked from the jar into the configured workbook directory.
const workbookName = "ssrm-drawings-assets.xlsx";
// Global GridJs instance
let xs = null;

// ----------------------------------------------------------------
// Main entry point - called when the page finishes loading
// ----------------------------------------------------------------
$(function () {
    const uid = generateUUID();               // Unique session identifier
    // Build the request URL with query string parameters
    const requestUrl = `${queryJsonUrl}?filename=${encodeURIComponent(workbookName)}&uid=${uid}`;
    // ----------------------------------------------------------------
    // 1. AJAX request: obtain the workbook envelope from the server
    // ----------------------------------------------------------------
    $.ajax({
        url: requestUrl,
        method: "GET",
        dataType: "text",          // Server returns plain text (JSON string)
        success: function (responseJsonString) {
            const jsondata = JSON.parse(responseJsonString);
            loadWithOption(jsondata);
        },
        error: function (xhr, status, err) {
            console.error("Failed to load workbook JSON:", err);
        }
    });
});

/**
 * Loads the envelope into the GridJs UI and applies the required options.
 * @param {Object} jsondata - The deserialized envelope returned by LoadSpreadsheet.
 */
function loadWithOption(jsondata) {
    // ----------------------------------------------------------------
    // 2. Define GridJs load options
    // ----------------------------------------------------------------
    const option = {
        // SSRM is served read-only: the legacy write path refuses any workbook the
        // SSRM engine owns, so the client is constructed in read mode instead of
        // letting a keystroke reach UpdateCell.
        mode: 'read',
        // Server-side update endpoint, kept for the non-SSRM fallback path
        updateMode: 'server',
        updateUrl: updateUrl,
        // UI language (change as needed)
        local: 'en',
        // Resolved while the spreadsheet is constructed, so it has to come from
        // the options; setImageInfo alone is already too late.
        loadingGif: '/content/img/loading.gif',
        // -----------------------------------------------------------------
        // SSRM: the envelope returned by LoadSpreadsheet carries the ssrm
        // flags plus the first row block, so the UI keeps asking for blocks
        // while the visitor scrolls instead of holding 20 000 rows.
        // There is no enable flag: the server decides per sheet.
        // -----------------------------------------------------------------
        ssrm: {
            initUrl: ssrmInitUrl,
            blockUrl: ssrmBlockUrl,
            statusUrl: ssrmStatusUrl,
            searchUrl: ssrmSearchUrl,
            bundleUrl: ssrmBundleUrl,
            overscan: 1,          // extra blocks loaded around the viewport
            concurrency: 4,       // parallel block requests
            cacheBlocks: 40,      // blocks kept in memory on the client
            debounce: 80          // scroll settling time in milliseconds
        }
    };
    // Clean any previous instance
    $('#gridjs-demo-uid').empty();
    // The whole envelope is handed to loadData: for an SSRM workbook the client
    // needs the root uniqueid to key its block requests, not just the sheets.
    const filename = jsondata.filename;
    const activeSheetName = jsondata.actname;
    // ----------------------------------------------------------------
    // 3. Initialise GridJs and bind it to the placeholder div
    // ----------------------------------------------------------------
    xs = x_spreadsheet('#gridjs-demo-uid', option);
    // ----------------------------------------------------------------
    // 4. Register the image, download and lazy loading URLs BEFORE the
    // data arrives, so every cell and control already points at a real route
    // ----------------------------------------------------------------
    xs.setImageInfo(imageUrl, imageUploadUrl1, imageUploadUrl2, imageCopyUrl, 1000, "/content/img/loading.gif");
    xs.setFileDownloadInfo(fileDownloadUrl);
    xs.setOleDownloadInfo(oleDownloadUrl);
    xs.setLazyLoadingUrl(lazyLoadingUrl);
    xs.loadData(jsondata, activeSheetName)
        .updateCellError(function (msg) {
            console.error("Cell update error:", msg);
        });
    // Optional UI tweaks
    if (!jsondata.showtabs) {
        xs.bottombar.hide();               // Hide sheet tabs if not required
    }
    // Store unique identifier and original filename (used by the server)
    xs.setUniqueId(jsondata.uniqueid);
    xs.setFileName(filename);
    // ----------------------------------------------------------------
    // 5. Set the active cell (fallback to A1 if needed)
    // ----------------------------------------------------------------
    if (xs.getActiveSheetName() == activeSheetName) {
        xs.setActiveCell(jsondata.actrow, jsondata.actcol);
    } else {
        // Fallback - set A1 as active cell
        xs.setActiveCell(0, 0);
    }
    // URL to reopen the demo page
    xs.setOpenFileUrl("/");
}
