package com.brotherselectronics.orderregistration.catalog.controllers;


import com.brotherselectronics.orderregistration.catalog.controllers.docs.CategoryControllerSwagger;
import com.brotherselectronics.orderregistration.catalog.domain.entities.Category;
import com.brotherselectronics.orderregistration.catalog.services.CategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static org.springframework.http.ResponseEntity.ok;

@RestController
@RequestMapping("/categories")
@RequiredArgsConstructor
public class CategoryController implements CategoryControllerSwagger {
    private final CategoryService service;

    @GetMapping("/{key}")
    public ResponseEntity<Category> findByKey(@PathVariable("key") String key) {
        return ok(service.findByKey(key));
    }

    @GetMapping
    public ResponseEntity<List<Category>> findAll() {
        return ok(service.findAll());
    }

}