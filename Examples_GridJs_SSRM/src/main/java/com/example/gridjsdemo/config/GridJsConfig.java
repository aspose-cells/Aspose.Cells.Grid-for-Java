package com.example.gridjsdemo.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.aspose.gridjs.GridJsOptions;
import com.aspose.gridjs.SsrmOptions;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * Configures Aspose.Cells GridJs options.
 */
@Configuration
public class GridJsConfig {

    @Bean
    public GridJsOptions gridJsOptions(
            @Value("${gridjs.cache-directory}") String cacheDirectory) {
        GridJsOptions options = new GridJsOptions();

        // Directory where temporary files (JSON cache, SSRM block files, drawing bundles) are stored
        try {
            Files.createDirectories(Paths.get(cacheDirectory));
        } catch (IOException e) {
            throw new IllegalStateException("Unable to create the GridJS cache directory", e);
        }
        options.setFileCacheDirectory(cacheDirectory);

        // Base route used by the GridJs controller
        options.setBaseRouteName("/GridJs");

        // -----------------------------------------------------------------
        // SSRM switch. BlockRowSize is both the number of rows served per
        // block and the activation threshold: below SsrmOptions.MIN_BLOCK_ROW_SIZE
        // (200) the value is ignored and every sheet keeps the regular whole
        // sheet path. The default is 0, so SSRM stays off unless it is set here.
        // A sheet only qualifies when it holds at least BlockRowSize data rows.
        // -----------------------------------------------------------------
        SsrmOptions ssrm = options.getSsrm();
        ssrm.setBlockRowSize(SsrmOptions.MIN_BLOCK_ROW_SIZE);
        options.setSsrm(ssrm);

        return options;
    }
}
