package com.example.gridjsdemo.config;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;

import javax.annotation.PreDestroy;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import com.aspose.cells.License;
import com.aspose.gridjs.SsrmEngine;

/**
 * Prepares everything the SSRM demo needs before the first request is served:
 * the Aspose.Cells license, the sample workbook the browser asks for, and a clean
 * shutdown of the SSRM builder workers.
 */
@Component
public class SsrmBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SsrmBootstrap.class);

    /** Committed sample workbook, carried inside the jar and unpacked on startup. */
    public static final String WORKBOOK_FILE_NAME = "ssrm-drawings-assets.xlsx";

    private static final String WORKBOOK_RESOURCE = "sample/" + WORKBOOK_FILE_NAME;

    private final Path workbookDirectory;
    private final String licensePath;

    public SsrmBootstrap(@Value("${gridjs.workbook-directory}") String workbookDirectory,
                         @Value("${gridjs.license-path}") String licensePath) {
        this.workbookDirectory = Paths.get(workbookDirectory).toAbsolutePath().normalize();
        this.licensePath = licensePath;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        applyLicense();
        unpackSampleWorkbook();
    }

    /**
     * GridJs reads workbooks from a directory on disk, so the sample is copied out of the jar
     * on startup. An existing file is left alone, which keeps a locally edited sample standing.
     */
    private void unpackSampleWorkbook() throws IOException {
        Path workbook = workbookDirectory.resolve(WORKBOOK_FILE_NAME);
        if (Files.isRegularFile(workbook)) {
            log.info("SSRM sample workbook ready at {}", workbook);
            return;
        }
        Files.createDirectories(workbookDirectory);
        try (InputStream in = new ClassPathResource(WORKBOOK_RESOURCE).getInputStream()) {
            Files.copy(in, workbook);
        }
        log.info("SSRM sample workbook unpacked to {}", workbook);
    }

    /**
     * GridJs runs on the Aspose.Cells API, so it needs the Aspose.Cells license.
     * Without it the workbook the demo serves carries an extra Evaluation Warning sheet.
     * The license is never committed: point ASPOSE_LICENSE_PATH at a copy that stays outside
     * the repository, drop any *.lic file next to the working directory, or mount one at
     * /app/license in a container. Aspose license file names are arbitrary, only the .lic
     * extension is fixed, so the directory lookup takes every *.lic it finds, the
     * alphabetically first one winning.
     */
    private void applyLicense() {
        for (String configured : licenseCandidates()) {
            try {
                Path candidate = Paths.get(configured);
                if (!Files.isRegularFile(candidate)) {
                    continue;
                }
                new License().setLicense(candidate.toAbsolutePath().toString());
                log.info("Aspose.Cells license set from {}", candidate.toAbsolutePath());
                return;
            } catch (Exception e) {
                log.warn("Aspose.Cells license could not be loaded from {}: {}", configured, e.getMessage());
            }
        }
        log.info("No Aspose.Cells license found; the demo runs in evaluation mode");
    }

    /** Configured path first, then the container convention, then any *.lic in the working directory. */
    private String[] licenseCandidates() {
        File[] local = new File(".").listFiles((dir, name) -> name.toLowerCase().endsWith(".lic"));
        int count = local == null ? 0 : local.length;
        String[] candidates = new String[count + 2];
        candidates[0] = licensePath;
        candidates[1] = "/app/license";
        for (int i = 0; i < count; i++) {
            candidates[i + 2] = local[i].getPath();
        }
        Arrays.sort(candidates, 2, 2 + count);
        return candidates;
    }

    /**
     * SSRM keeps one builder worker per open workbook alive for a while; stopping them on
     * shutdown releases those workers and their temporary block files right away.
     */
    @PreDestroy
    public void shutdownSsrmEngine() {
        try {
            SsrmEngine.getOrCreate().shutdown();
        } catch (Exception e) {
            log.warn("SSRM engine shutdown skipped: {}", e.getMessage());
        }
    }
}
