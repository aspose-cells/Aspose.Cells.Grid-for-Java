package com.example.gridjsdemo;

import org.springframework.boot.SpringApplication;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import com.aspose.gridjs.GridJsService;

@ComponentScan(basePackages = { "com.example.gridjsdemo", "com.aspose.gridjs" } )
   // ,excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = GridJsService.class))
@SpringBootApplication
public class DemoApplication {

	public static void main(String[] args) throws Exception {
 
		 SpringApplication.run(DemoApplication.class, args);
	}
	
}
