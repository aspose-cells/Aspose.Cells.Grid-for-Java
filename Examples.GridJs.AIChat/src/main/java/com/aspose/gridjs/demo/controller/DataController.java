package com.aspose.gridjs.demo.controller;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.UUID;
import java.util.stream.Stream;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.ModelAndView;

@Controller
public class DataController {
    private static final String GRANT = "gridjs.workbook.";

    @Value("${testconfig.ListDir}")
    private Path listDir;
    @Value("${testconfig.UploadPath}")
    private Path uploadDir;
    @Value("${testconfig.FileName}")
    private String testFileName;

    @GetMapping("/")
    public String home() {
        return "redirect:/gridjsdemo/list";
    }

    @GetMapping("/gridjsdemo/list")
    public ModelAndView listFiles() throws IOException {
        try (Stream<Path> files = Files.list(listDir)) {
            return new ModelAndView("list", "filelist", files
                .filter(file -> Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS))
                .map(file -> file.getFileName().toString())
                .filter(name -> !name.startsWith(".")).sorted().toList())
                .addObject("directory", listDir.toAbsolutePath().normalize().toString());
        }
    }

    @GetMapping("/gridjsdemo/index")
    public ModelAndView index(HttpSession session) {
        return open(testFileName, session, false);
    }

    @GetMapping("/gridjsdemo/Uidtml")
    public ModelAndView permanent(@RequestParam String filename, HttpSession session) {
        return open(filename, session, false);
    }

    @GetMapping("/gridjsdemo/Xspreadtml")
    public ModelAndView highlight(@RequestParam String filename, HttpSession session) {
        return open(filename, session, true);
    }

    private ModelAndView open(String filename, HttpSession session, boolean highlight) {
        checkName(filename);
        Path path = listDir.resolve(filename);
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        String key = "gridjs.permanent." + filename;
        String uid = highlight ? null : (String) session.getAttribute(key);
        if (uid == null) {
            uid = UUID.randomUUID().toString();
            if (!highlight) session.setAttribute(key, uid);
        }
        return editor(session, uid, path, false, highlight);
    }

    @PostMapping("/gridjsdemo/upload")
    public ModelAndView upload(@RequestParam("file") MultipartFile file, HttpSession session,
                               @RequestParam(required = false) String demotype) throws IOException {
        String filename = file.getOriginalFilename();
        checkName(filename);
        if (file.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        String uid = UUID.randomUUID().toString();
        Path directory = Files.createDirectories(uploadDir.resolve(uid));
        Path path = directory.resolve(filename);
        file.transferTo(path);
        return editor(session, uid, path, true, "".equals(demotype));
    }

    private static void checkName(String name) {
        if (name == null || name.isBlank() || name.startsWith(".") || name.contains("/")
                || name.contains("\\") || name.contains(":") || name.indexOf(0) >= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }

    record WorkbookFile(Path path, boolean uploaded) {}

    private ModelAndView editor(HttpSession session, String uid, Path path, boolean uploaded, boolean highlight) {
        session.setAttribute(GRANT + uid, new WorkbookFile(path, uploaded));
        return new ModelAndView("index").addObject("file", path.getFileName().toString())
            .addObject("uid", uid).addObject("uploaded", uploaded)
            .addObject("highlight", highlight);
    }

    static WorkbookFile requireWorkbook(HttpServletRequest request, String uid) {
        if (uid == null || uid.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        HttpSession session = request.getSession(false);
        if (session == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        if (!(session.getAttribute(GRANT + uid) instanceof WorkbookFile file)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return file;
    }
}
