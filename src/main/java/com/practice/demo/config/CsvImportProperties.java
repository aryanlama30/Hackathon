package com.practice.demo.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Configuration for importing the real supermarket CSV exports into the
 * existing H2 database at startup.
 */
@Component
@ConfigurationProperties(prefix = "bento.csv-import")
public class CsvImportProperties {

    /** Whether CSV import runs at application startup. */
    private boolean enabled = true;

    /** CSV with the bento catalog (bento_id,bento_name,category,price,active). */
    private String bentosFile = "data/bentos.csv";

    /** CSV with daily sales history per bento. */
    private String salesFile = "data/bento_sales.csv";

    /** CSV with daily customer interaction history per bento. */
    private String interactionsFile = "data/bento_interactions.csv";

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getBentosFile() {
        return bentosFile;
    }

    public void setBentosFile(String bentosFile) {
        this.bentosFile = bentosFile;
    }

    public String getSalesFile() {
        return salesFile;
    }

    public void setSalesFile(String salesFile) {
        this.salesFile = salesFile;
    }

    public String getInteractionsFile() {
        return interactionsFile;
    }

    public void setInteractionsFile(String interactionsFile) {
        this.interactionsFile = interactionsFile;
    }
}
