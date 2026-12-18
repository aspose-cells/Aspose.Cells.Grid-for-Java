package com.example.gridjsdemo.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import com.aspose.gridjs.GridJsOptions;
import com.aspose.gridjs.GridJsService;

/**
 * Configures Aspose.Cells GridJs options.
 */
@Configuration
public class GridJsConfig {

    @Bean
    public GridJsOptions gridJsOptions() {
        GridJsOptions options = new GridJsOptions();

        // Directory where temporary files (e.g., JSON cache) are stored
        options.setFileCacheDirectory("D:/storage/Aspose.Cells.GridJs/");


        // Base route used by the GridJs controller
        options.setBaseRouteName("/GridJs");

        // Enable SSRM (server-side row model). BlockRowSize >= 200 turns SSRM on;
        // a sheet takes the SSRM path when its data row count reaches BlockRowSize.
        //options.getSsrm().setBlockRowSize(200);

        return options;
    }

//    @Primary
//    @Bean
//    public GridJsService gridJsService(GridJsOptions options) throws Exception {
//        // Use single-parameter constructor (without CoWorkUserProvider & ISsrmWorkbookAuthorizer)
//        // This matches the original working configuration before multi-user SSRM support was added.
//        return new GridJsService(options);
//    }
}