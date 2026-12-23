package com.sportstore.catalog;

import java.util.Optional;

import org.salespointframework.catalog.Catalog;

public interface SportCatalog extends Catalog<SportCatalogItem> {
    Optional<SportCatalogItem> findBySkuIgnoreCase(String sku);
}
