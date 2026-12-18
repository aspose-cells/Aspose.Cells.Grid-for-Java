package com.example.gridjsdemo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import com.aspose.cells.Workbook;
import com.aspose.cells.Worksheet;
import com.aspose.gridjs.GridJsOptions;
import com.aspose.gridjs.SsrmOptions;
import com.example.gridjsdemo.config.SsrmBootstrap;

@SpringBootTest
class DemoApplicationTests {

	@Autowired
	GridJsOptions gridJsOptions;

	@Value("${gridjs.workbook-directory}")
	String workbookDirectory;

	@Test
	void contextLoads() {
	}

	/** SSRM only turns on at the published minimum block size of 200 rows. */
	@Test
	void ssrmBlockRowSizeMeetsTheActivationGate() {
		SsrmOptions ssrm = gridJsOptions.getSsrm();
		assertNotNull(ssrm, "GridJsOptions must expose an SsrmOptions instance");
		assertEquals(SsrmOptions.MIN_BLOCK_ROW_SIZE, ssrm.getBlockRowSize());
		assertEquals(200, SsrmOptions.MIN_BLOCK_ROW_SIZE);
	}

	/** The committed sample workbook is unpacked from the jar and holds the sheets the demo describes. */
	@Test
	void sampleWorkbookCarriesSsrmSizeAndDrawings() throws Exception {
		Path workbook = Paths.get(workbookDirectory).resolve(SsrmBootstrap.WORKBOOK_FILE_NAME);
		assertTrue(Files.isRegularFile(workbook), "expected " + workbook + " to be unpacked on startup");

		Workbook wb = new Workbook(workbook.toString());
		try {
			assertEquals(4, wb.getWorksheets().getCount(), "three SSRM sheets plus the whole-sheet one");
			Worksheet big = wb.getWorksheets().get(0);
			assertEquals("BigSSRM", big.getName(), "sheet index 0 must stay s0");
			assertEquals(44999, big.getCells().getMaxDataRow(), "45 000 data rows, well past the 200 row gate");
			// Aspose.Cells lists a chart in both collections, so the drawing objects are
			// counted once here: two pictures and two charts.
			assertEquals(4, big.getShapes().getCount(),
					"the pictures and charts are mounted through the SSRM drawing metadata");
			assertEquals(2, big.getCharts().getCount());
			assertEquals(4, wb.getWorksheets().get(1).getCells().getMaxDataRow(),
					"SmallNormal stays below the activation gate and keeps the whole-sheet path");
		} finally {
			wb.dispose();
		}
	}
}
