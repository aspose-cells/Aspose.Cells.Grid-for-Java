package com.aspose.gridjs.demo;

import com.aspose.gridjs.GridJsOptions;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MyConfig {
    @Bean
    public GridJsOptions gridJsOptions(@Value("${testconfig.CachePath}") Path cache,
                                       @Value("${testconfig.AsposeLicensePath}") Path license) throws Exception {
        if (Files.isRegularFile(license)) {
            new com.aspose.cells.License().setLicense(license.toString());
        }
        GridJsOptions options = new GridJsOptions();
        options.setFileCacheDirectory(Files.createDirectories(cache).toAbsolutePath().toString());
        options.setBaseRouteName("/GridJs2");
        return options;
    }
}
