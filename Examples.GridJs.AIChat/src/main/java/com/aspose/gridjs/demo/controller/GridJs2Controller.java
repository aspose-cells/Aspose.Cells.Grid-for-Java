package com.aspose.gridjs.demo.controller;

import com.aspose.gridjs.GridJsControllerBase;
import com.aspose.gridjs.IGridJsService;
import java.nio.file.Path;
import java.util.zip.GZIPOutputStream;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/GridJs2")
public class GridJs2Controller extends GridJsControllerBase {
    public GridJs2Controller(IGridJsService gridJsService) {
        super(gridJsService);
    }

    private Path resolve(HttpServletRequest request, String filename, String uid) {
        var file = DataController.requireWorkbook(request, uid);
        if (file.uploaded() != request.getServletPath().endsWith("FromUpload")
                || !file.path().getFileName().toString().equals(filename)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return file.path();
    }

    @GetMapping(value = "/DetailFileJsonWithUid", produces = "text/plain;charset=UTF-8")
    public String detail(@RequestParam String filename, @RequestParam String uid,
                         HttpServletRequest request) throws Exception {
        Path path = resolve(request, filename, uid);
        return _gridJsService.detailFileJsonWithUid(path.toString(), uid).toString();
    }

    @GetMapping({"/DetailStreamJsonWithUid", "/DetailStreamJsonWithUidFromUpload"})
    public void stream(@RequestParam String filename, @RequestParam String uid,
                       HttpServletRequest request, HttpServletResponse response) throws Exception {
        Path path = resolve(request, filename, uid);
        response.setContentType("application/json");
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Content-Encoding", "gzip");
        try (var gzip = new GZIPOutputStream(response.getOutputStream())) {
            _gridJsService.detailStreamJsonWithUid(gzip, path.toString(), uid);
        }
    }
}
