# Aspose.Cells GridJS SSRM for Java — Server Side Row Model

[Product Page](https://products.aspose.com/cells/java) | [Documentation](https://docs.aspose.com/cells/java/aspose-cells-gridjs/) | [API Reference](https://reference.aspose.com/cells/java/com.aspose.gridjs/) | [Support](https://forum.aspose.com/c/cells)

This Spring Boot example loads a 45 000 row worksheet through the **Server Side Row Model** (SSRM):
the browser receives gzip compressed **row blocks** instead of one whole sheet payload, and the
sheet pictures are served as a lazily mounted **bundle zip** as the visitor scrolls.

The page is plain `<script>` tags against the `gridjs-spreadsheet` build on unpkg, so this example has no
frontend toolchain at all — no npm install, no bundler, nothing to build.

| Piece | Version |
|---|---|
| Java | 17 or newer |
| Spring Boot | 2.7.18 |
| Aspose.Cells / Aspose.Cells GridJs | **26.12** |
| `gridjs-spreadsheet` (unpkg browser build) | 26.12 or newer |

The `ssrm` option block has been part of the browser build since 26.12, so the unpkg tag needs no version
suffix; anything older than 26.12 ignores it and renders the whole sheet.

## What SSRM changes

### The 200 row activation gate

SSRM is opt-in through the configured block size, and the block size doubles as the threshold:

```java
SsrmOptions ssrm = options.getSsrm();          // default block size is 0, so SSRM stays off
ssrm.setBlockRowSize(SsrmOptions.MIN_BLOCK_ROW_SIZE);   // 200
options.setSsrm(ssrm);
```

`SsrmOptions.MIN_BLOCK_ROW_SIZE` is **200**. A smaller value is ignored and every sheet keeps the
regular whole sheet path. On top of that a sheet only qualifies when
`maxDataRow + 1 >= blockRowSize`, i.e. it needs at least 200 data rows.

The committed sample workbook is arranged so both branches are visible on one page:

| Sheet | Data rows | Path |
|---|---|---|
| `BigSSRM` | 45 000 (`s0`) | SSRM row blocks + a two picture bundle |
| `ChartOnly` | 300 (`s2`) | SSRM row blocks, and no bundle because its only drawing is a chart |
| `RefImage` | 300 (`s3`) | SSRM row blocks + one bundle entry shared by two pictures |
| `SmallNormal` | 5 (`s1`) | regular whole sheet |

### The streaming envelope is required

SSRM metadata is only emitted by the streaming service call, so `LoadSpreadsheet` writes straight to
the servlet output stream:

```java
response.setContentType("text/plain; charset=UTF-8");
try (OutputStream out = response.getOutputStream()) {
    _gridJsService.detailStreamJsonWithUid(out, file.toString(), uid);
    out.flush();
}
```

The non streaming `detailFileJsonWithUid(...)` returns the same sheets but never carries the SSRM
flags, so the client would fall back to loading all 45 000 rows.

The response is a JSON **envelope** whose root holds `uniqueid`, `filename`, `actname`, `actrow`,
`actcol`, `showtabs` and a `data` array of sheets. Each qualifying sheet object carries
`"ssrm": true` plus its first block. Hand the **whole envelope** to `loadData()`:

```javascript
spreadsheet.loadData(payload, payload.actname);   // correct
spreadsheet.loadData(payload.data, payload.actname); // throws:
// SSRM envelope requires a non-empty root uniqueid
```

`sheetId` is always `"s" + sheetIndex`, so the first sheet is `s0`. Anything else is rejected.

### `loadingGif` is a constructor option

The client resolves the loading-indicator URL while it constructs the spreadsheet, so it has to be
part of the option block:

```javascript
const option = {
  loadingGif: '/content/img/loading.gif',   // read at construction time
  ssrm: { /* ... */ }
};
xs = x_spreadsheet('#gridjs-demo-uid', option);
```

`setImageInfo(...)` also takes the indicator as its last argument, but it runs after construction, so
on its own it cannot stop the first render from asking for the built-in default
`content/img/updating.gif` relative to the page — a 404 in the network log.

Register the image, download and lazy loading URLs before `loadData` anyway, so every cell and
control already points at a real route when the first block is rendered:

```javascript
spreadsheet.setImageInfo('/GridJs/ImageUrl', '/GridJs/AddImage', '/GridJs/AddImageByURL',
                         '/GridJs/CopyImage', 5678, '/content/img/loading.gif');
spreadsheet.setFileDownloadInfo('/GridJs/Download');
spreadsheet.setOleDownloadInfo('/GridJs/Ole');
spreadsheet.setLazyLoadingUrl('/GridJs/LazyLoadingStreamJson');
spreadsheet.loadData(payload, payload.actname);
```

### Editing an SSRM sheet is rejected

The sample workbook is served read-only. In 26.12 the legacy write path refuses any workbook the SSRM engine
owns, including its small non-SSRM sheets, and points at the service-level API instead:

```
POST /GridJs/UpdateCell  ->  200
{"Error":"Workbook '…' is owned by SSRM; use SsrmApplyOperationsAsync."}
```

`SsrmApplyOperationsAsync` is on `IGridJsService`, not on `GridJsControllerBase`, so there is no HTTP
route for it and the UI has no edit entry point for an SSRM workbook. The client's `updateCellError`
handler is where that message surfaces, which is why the page is constructed with `mode: 'read'` —
without it the UI looks editable, the first keystroke posts to `UpdateCell`, and that error body is what
comes back.

### Client option block

```javascript
const option = {
  mode: 'read',         // an SSRM workbook is served read-only
  updateMode: 'server',
  updateUrl: '/GridJs/UpdateCell',
  local: 'en',
  loadingGif: '/content/img/loading.gif',
  ssrm: {
    initUrl:   '/GridJs/SsrmInit',
    blockUrl:  '/GridJs/SsrmBlock',
    statusUrl: '/GridJs/SsrmGenerationStatus',
    searchUrl: '/GridJs/SsrmSearch',
    bundleUrl: '/GridJs/SsrmBundle',
    overscan: 1,        // extra blocks loaded around the viewport
    concurrency: 4,     // parallel block requests
    cacheBlocks: 40,    // blocks kept in memory on the client
    debounce: 80,       // scroll settling time in milliseconds
  }
}
```

There is no `enable` flag and no `batchUrl`: the server decides per sheet.

## Server endpoints

The five SSRM routes come from `com.aspose.gridjs.GridJsControllerBase`; this project only adds
`LoadSpreadsheet`. Every route below is also served under `/GridJs2`.

| Method | Route | Parameters | Response |
|---|---|---|---|
| GET | `/GridJs/LoadSpreadsheet` | `filename`, `uid` | `text/plain` JSON envelope, `"ssrm": true` and `"sheetid": "s0"` per qualifying sheet |
| POST | `/GridJs/SsrmInit` | form `uid`, `sheetId`, `locale` | JSON: `generationId`, `sourceRevision`, `dataVersion`, `metadataVersion`, `blockRowSize`, `rowCount`, `totalBlocks`, `firstBlocks[]`, `metadata{…}` |
| GET | `/GridJs/SsrmBlock` | `uid`, `sheetId`, `generationId`, `blockIdx` | `application/json`, `Content-Encoding: gzip`, plus `X-Ssrm-Generation`, `X-Ssrm-Current-Generation`, `X-Ssrm-Data-Version`, `X-Ssrm-Metadata-Version` |
| GET | `/GridJs/SsrmBundle` | `uid`, `sheetId`, `generationId` | `application/zip` with `p.<id>.<tick>`, `s.<id>.<tick>`, `bg_<tick>` entries, `X-Ssrm-Generation`; **404 with an empty body** when the sheet has no raster drawing |
| GET | `/GridJs/SsrmGenerationStatus` | `uid`, `sheetId` | JSON generation state: `blocksGenerated`, `generations[].state`, `ready`, `total` |
| POST | `/GridJs/SsrmSearch` | form `uid`, `sheetId`, `generationId`, `query`, `lookin`, `within`, `searchBy`, `iscasesense`, `matchwhole`, `maxResults` | JSON `SsrmSearchResult`: `total`, `returned`, `truncated`, `sheets[]`, `matches[{sheetId, ri, ci, text, hit}]` |

`metadata` holds `colCount`, `cols[]`, `styles[]`, `stylesChecksum`, `merges[]`, `freezeRows`,
`freezeCols`, `rowinfo` and `drawings`, plus `bgimage` on a sheet that sets a background. `drawings`
is the wrapper `{count, truncated, bundle, items[]}`: a picture or shape item carries the `tick` that
names its bundle entry, and a chart item carries no `tick` but a `spec` object with the full chart
model, so charts never need the zip. The client renders a chart from that `spec` and paints it onto the
drawing layer, which is why the `ChartOnly` sheet displays its chart while `SsrmBundle` answers 404 for it.

| Situation | Status | Body |
|---|---|---|
| `uid` or `sheetId` missing, or a `sheetId` that is not `"s" + index` | 400 | empty |
| `blockIdx` outside `0 .. totalBlocks-1` | 400 | empty |
| `SsrmBlock` for a generation the server no longer holds | 404 | empty |
| `SsrmBundle` for a sheet with no picture or shape to serve | 404 | empty |
| `SsrmBundle` for a superseded generation | 409 | `{"error":"stale generation","currentGenerationId":"g-…"}` |
| `SsrmSearch` for a superseded generation | 409 | the normal result with `stale: true` and `currentGenerationId` |
| `SsrmInit` for a sheet the envelope did not mark | 200 | a one-block generation |
| `SsrmInit` for a `uid` that has no workbook loaded | 500 | the Spring error body |

The `SsrmInit` 200 row is worth noting: the activation gate is applied when `LoadSpreadsheet` builds the
envelope, not inside `SsrmInit`. Asking for `s1` — the five row `SmallNormal` sheet — still starts a
generation, but the client never asks because that sheet carries no `"ssrm"` flag. The 500 row is a gap
in `GridJsControllerBase` rather than in the demo: the action only catches `InvalidOperationException`
and `ArgumentException`, and a workbook that was never loaded raises something else. The .NET and Python
demos answer the same request the same way.

The `metadata.drawings.items[]` array returned by `SsrmInit` is what the client mounts lazily. On
`BigSSRM` one picture sits at row 2 and the other at row 5 999, so the second one can only arrive
through a bundle plus a block the visitor has scrolled to.

`server.compression.enabled=false` is set in `application.properties` on purpose: `SsrmBlock` already
returns gzipped bytes and a second encoder would double encode them.

## The sample workbook ships with the demo

`src/main/resources/sample/ssrm-drawings-assets.xlsx` is committed and travels inside the jar.
`SsrmBootstrap` copies it into the configured workbook directory on startup, because GridJs reads
workbooks from disk, and leaves an existing file alone so a locally edited sample survives a restart.
Nothing is generated, so a clean clone serves the demo on the first request.

- `BigSSRM` — 45 000 data rows across three populated columns, with numeric values in column `B`,
  19 served columns and a 21 entry style table. It carries two pictures (rows 2 and 5 999) and two
  charts, titled *SSRM chart* and *Far source*.
- `SmallNormal` — 5 data rows, which keeps it on the regular whole sheet path, and one picture that
  the sheet payload serves inline.
- `ChartOnly` — 300 rows and one chart. SSRM is on for its rows, yet `SsrmBundle` answers 404 for it
  because a chart needs no raster entry.
- `RefImage` — 300 rows and two pictures built from the same image bytes, which the bundle stores once.

## Requirements

- Java 17 or newer
- Aspose.Cells and Aspose.Cells GridJs **26.12** (resolved by Maven from `https://releases.aspose.com/java/repo/`)

The Maven wrapper is included, so a separate Maven installation is not required. The spreadsheet UI comes
from unpkg, so no Node.js or npm installation is involved either.

## Run it

```bash
./mvnw -DskipTests spring-boot:run
```

Spring Boot starts on port `8080` and unpacks `ssrm-drawings-assets.xlsx` into `./workbooks` while it
boots. Open <http://127.0.0.1:8080/>, which loads the workbook straight into the sheet. Scroll down the
`BigSSRM` sheet: blocks of 200 rows are fetched on demand, and the picture at row 5 999 is mounted as
its row comes into view. The `SmallNormal` tab still loads as one sheet.

## Configuration

| Environment variable | Property | Default | Purpose |
|---|---|---|---|
| `GRIDJS_SERVER_PORT` | `server.port` | `8080` | HTTP port |
| `GRIDJS_WORKBOOK_DIR` | `gridjs.workbook-directory` | `./workbooks` | Where the sample workbook is unpacked and read |
| `GRIDJS_CACHE_DIR` | `gridjs.cache-directory` | `./grid_cache` | GridJs JSON, block and bundle cache |
| `ASPOSE_LICENSE_PATH` | `gridjs.license-path` | `./Aspose.Cells.lic` | Optional license file, any name |

```bash
GRIDJS_WORKBOOK_DIR=/data/workbooks ASPOSE_LICENSE_PATH=/secure/Aspose.Cells.lic ./mvnw spring-boot:run
```

### License

The demo runs in evaluation mode unless a license is found. GridJs builds on the Aspose.Cells API, so
without a license Aspose.Cells adds an **Evaluation Warning** worksheet, which shifts the sheet
indexes and therefore the `s0` sheet id the SSRM client asks for. Supply a license to reproduce the
`sheetId=s0` behaviour. Keeping the file outside the project is the cleaner option, because nothing then
sits in the folder you publish:

```bash
ASPOSE_LICENSE_PATH=/secure/Aspose.Cells.lic ./mvnw spring-boot:run
```

Copying it next to the project works too:

```bash
cp /path/to/Aspose.Cells.lic ./Aspose.Cells.lic
```

The startup lookup is `ASPOSE_LICENSE_PATH`, then `/app/license`, then any `*.lic` file in the working
directory. Aspose license file names are arbitrary, only the `.lic` extension is conventional, and `*.lic`
plus `license` are git ignored and docker ignored, so a license is never committed and never baked into an
image.

## Check the endpoints by hand

```bash
# 1. the envelope must carry a root uniqueid and mark three sheets as ssrm
curl -s "http://127.0.0.1:8080/GridJs/LoadSpreadsheet?filename=ssrm-drawings-assets.xlsx&uid=demo-1" \
  | python3 -c "import json,sys; d=json.load(sys.stdin); print(d['uniqueid'], [(s['name'], s.get('ssrm')) for s in d['data']])"

# 2. the SSRM manifest for the first sheet
curl -s -X POST -d "uid=demo-1&sheetId=s0&locale=en" http://127.0.0.1:8080/GridJs/SsrmInit \
  | python3 -c "import json,sys; d=json.load(sys.stdin); print(d['blockRowSize'], d['rowCount'], d['totalBlocks'], d['metadata']['drawings']['count'])"

# 3. one gzip compressed row block
curl -s -D - -o block3.json.gz "http://127.0.0.1:8080/GridJs/SsrmBlock?uid=demo-1&sheetId=s0&generationId=<generationId>&blockIdx=3"

# 4. the drawing bundle
curl -s -o bundle.zip "http://127.0.0.1:8080/GridJs/SsrmBundle?uid=demo-1&sheetId=s0&generationId=<generationId>"
unzip -l bundle.zip
```

## Tests

```bash
./mvnw test
```

`DemoApplicationTests` asserts the block size meets the 200 row gate, that the sample workbook is
unpacked on startup, that `BigSSRM` stays sheet index 0 with 45 000 data rows and two pictures plus two
charts, and that `SmallNormal` stays under the gate.

## Docker

```bash
docker compose up --build
```

Open <http://localhost:8080/>. The image has two stages: Maven with Java 17 packages Spring Boot, and an
Eclipse Temurin 17 JRE runs it as a non root user. There is no frontend stage because the browser build
comes from unpkg. The sample workbook travels inside the jar; `grid_cache` is a named volume, so built
blocks survive `docker compose down`.

```bash
docker compose down          # keeps the block cache
docker compose down --volumes  # deletes it
GRIDJS_JAVA_PORT=8090 docker compose up --build --detach
```

The Compose port binds to `127.0.0.1` by default. Add authentication and appropriate network controls
before exposing the GridJs editing endpoints publicly.

## Troubleshooting

### The sheet loads all rows instead of blocks

- `gridjs-spreadsheet` is not 26.12.0 or newer, so the `ssrm` option block is unknown.
- `options.getSsrm().setBlockRowSize(...)` is below 200, so the setting is ignored.
- The sheet has fewer than 200 data rows. `SmallNormal` is like that on purpose.
- `LoadSpreadsheet` was switched back to `detailFileJsonWithUid`; only the streaming call emits SSRM.

### `SSRM envelope requires a non-empty root uniqueid`

`loadData()` was handed `payload.data` instead of the whole envelope.

### `SsrmInit` returns an error for `sheetId`

The id must be `"s" + index`, for example `s0`. Names such as `BigSSRM` are rejected.

### Row block responses are corrupt or double encoded

`server.compression.enabled` was turned on. `SsrmBlock` already sets `Content-Encoding: gzip`.

### A drawing never appears

Confirm the bundle entries exist (`SsrmBundle` returns `application/zip`), that
`metadata.drawings.items[]` lists the object, and that its anchor row has been scrolled into view: a
drawing is mounted only once the block holding its anchor row is loaded.

## Related examples

- `Examples_GridJs_Simple` — the whole sheet path with the same backend shape.
- [.NET SSRM example](https://github.com/aspose-cells/Aspose.Cells.Grid-for-.NET) — the reference
  implementation this Java demo mirrors endpoint for endpoint.
