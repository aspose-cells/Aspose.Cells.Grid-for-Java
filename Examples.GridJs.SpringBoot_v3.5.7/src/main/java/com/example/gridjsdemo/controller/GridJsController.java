package com.example.gridjsdemo.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.aspose.gridjs.GridJsJakartaControllerBase;
import com.aspose.gridjs.GridJsService;
import com.aspose.gridjs.GridJsWorkbook;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPOutputStream;

/**
 * Demo controller for GridJs.
 *
 * <p>All GridJs endpoints (UpdateCell, AddImage, CopyImage, AddImageByURL, Image,
 * ImageUrl, Ole, GetFile, Download, SsrmInit, SsrmBlock, SsrmBundle,
 * SsrmGenerationStatus and SsrmSearch) are inherited from
 * {@link GridJsJakartaControllerBase}. This class only adds what is specific to
 * the demo: loading a workbook from the local files folder.</p>
 */
@RestController
@RequestMapping("/GridJs")
public class GridJsController extends GridJsJakartaControllerBase {
    @Autowired
    public GridJsController(GridJsService gridJsService) {
        super(gridJsService);
    }

    /**
     * Redirects to the demo page with a deterministic uid for the file,
     * so the workbook is opened under the same uid the SSRM engine registers.
     */
    @GetMapping("/Uidtml")
    public ResponseEntity<Void> uidtml(@RequestParam String filename) throws Exception {
        String uid = GridJsWorkbook.getUidForFile(filename);
        String target = "/?file=" + URLEncoder.encode(filename, StandardCharsets.UTF_8)
                + "&uid=" + URLEncoder.encode(uid, StandardCharsets.UTF_8);
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(target)).build();
    }

    /**
     * Streams the workbook JSON envelope (gzip encoded). For SSRM sheets the
     * envelope embeds the init payload so the client can skip the init request.
     */
    @GetMapping("/DetailStreamJsonWithUid")
    public ResponseEntity<byte[]> detailStreamJsonWithUid(@RequestParam String filename,
                                                          @RequestParam String uid) throws Exception {
        String fullFilePath = getFullFilePath(filename);
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (GZIPOutputStream gzip = new GZIPOutputStream(buffer)) {
            _gridJsService.detailStreamJsonWithUid(gzip, fullFilePath, uid);
        }
        return ResponseEntity.ok()
                .header("Content-Type", "application/json")
                .header("Content-Encoding", "gzip")
                .body(buffer.toByteArray());
    }

    /**
     * Resolve the physical file path. Adjust the base folder to match your environment.
     */
    private String getFullFilePath(String filename) {
        // Example: All Excel files are placed under src/main/resources/files/
        return "./src/main/resources/files/" + filename;
    }
}
