package com.example.gridjsdemo.controller;

import com.aspose.gridjs.GridJsControllerBase;
import com.aspose.gridjs.GridJsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * REST controller that handles GridJs operations such as loading a workbook,
 * updating cells, managing images, and downloading files.
 *
 * <p>{@link GridJsControllerBase} already exposes the five SSRM endpoints
 * (SsrmInit, SsrmBlock, SsrmBundle, SsrmGenerationStatus and SsrmSearch), so no
 * extra controller code is needed for them. They are reached through the route
 * prefixes declared below.</p>
 */
@RestController
@RequestMapping({"/GridJs", "/GridJs2"})
public class GridJsController extends GridJsControllerBase {
    private final Path workbookDirectory;

    @Autowired
    public GridJsController(
            GridJsService gridJsService,
            @Value("${gridjs.workbook-directory}") String workbookDirectory) {
        super(gridJsService);
        this.workbookDirectory = Paths.get(workbookDirectory).toAbsolutePath().normalize();
    }

    /**
     * Loads a workbook and streams the GridJs JSON envelope together with its unique id.
     *
     * <p>The SSRM flags and the inlined first row block are emitted by the streaming
     * envelope writer only. The non streaming {@code detailFileJsonWithUid} variant returns
     * the same sheets but never carries the SSRM metadata, so the response body is written
     * straight to the servlet output stream here.</p>
     *
     * @param filename Name of the Excel file located under the configured workbook folder.
     * @param uid      Unique identifier generated on the client side.
     */
    @GetMapping("/LoadSpreadsheet")
    public void loadSpreadsheet(@RequestParam String filename,
                                @RequestParam String uid,
                                HttpServletResponse response) throws Exception {
        Path file = resolveWorkbook(filename);
        if (!Files.isRegularFile(file)) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, "Workbook '" + filename + "' was not found.");
            return;
        }

        // Written synchronously on the request thread: GridJsService is request scoped,
        // so an async body writer would lose the request context.
        response.setContentType("text/plain; charset=UTF-8");
        try (OutputStream out = response.getOutputStream()) {
            _gridJsService.detailStreamJsonWithUid(out, file.toString(), uid);
            out.flush();
        }
    }

    /**
     * Resolve the physical file path. Adjust the base folder to match your environment.
     */
    private Path resolveWorkbook(String filename) {
        Path safeName = Paths.get(filename).getFileName();
        if (safeName == null || !safeName.toString().equals(filename)) {
            throw new IllegalArgumentException("Invalid workbook filename");
        }
        return workbookDirectory.resolve(safeName);
    }
    // -------------------------------------------------------------------------
    // The following endpoints simply delegate to the base implementation.
    // -------------------------------------------------------------------------
    @PostMapping("/UpdateCell")
    public ResponseEntity<String> updateCell(HttpServletRequest request) {
        try {
            return super.updateCell(request);
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
    @PostMapping("/AddImage")
    public ResponseEntity<String> addImage(@RequestParam(value = "image", required = false) MultipartFile file,
                                           @RequestParam("uid") String uid,
                                           @RequestParam("p") String p,
                                           @RequestParam(value = "control", required = false) String isControl) {
        return super.addImage(file, uid, p, isControl);
    }
    @PostMapping("/CopyImage")
    public ResponseEntity<String> copyImage(HttpServletRequest request) {
        return super.copyImage(request);
    }
    @PostMapping("/AddImageByURL")
    public ResponseEntity<String> addImageByUrl(HttpServletRequest request) {
        return super.addImageByUrl(request);
    }
    @GetMapping("/Image")
    public ResponseEntity<InputStreamResource> getImage(HttpServletRequest request) {
        return super.getImage(request);
    }
    @GetMapping("/ImageUrl")
    public ResponseEntity<String> getImageUrl(@RequestParam String id,
                                               @RequestParam String uid) {
        return super.getImageUrl(id, uid);
    }
    @GetMapping("/Ole")
    public ResponseEntity<?> getOle(HttpServletRequest request) {
        return super.getOle(request);
    }
    @GetMapping("/GetFile")
    public ResponseEntity<?> getFile(@RequestParam("id") String id) {
        return super.getFile(id);
    }
    @PostMapping("/Download")
    public ResponseEntity<String> download(HttpServletRequest request) {
        return super.download(request);
    }
}
