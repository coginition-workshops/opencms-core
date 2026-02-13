package org.opencms.microservices.search.service;

import org.apache.solr.client.solrj.SolrClient;
import org.apache.solr.client.solrj.SolrQuery;
import org.apache.solr.client.solrj.response.QueryResponse;
import org.apache.solr.client.solrj.response.SolrPingResponse;
import org.apache.solr.client.solrj.response.UpdateResponse;
import org.apache.solr.common.SolrDocument;
import org.apache.solr.common.SolrDocumentList;
import org.apache.solr.common.SolrInputDocument;
import org.opencms.microservices.search.dto.IndexStatusResponse;
import org.opencms.microservices.search.dto.SearchQueryRequest;
import org.opencms.microservices.search.dto.SearchResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class SolrSearchService {

    private final SolrClient solrClient;

    @Value("${opencms.solr.default-core:opencms}")
    private String defaultCore;

    public SolrSearchService(SolrClient solrClient) {
        this.solrClient = solrClient;
    }

    public SearchResult search(SearchQueryRequest request) throws Exception {
        String core = request.getIndexName() != null ? request.getIndexName() : defaultCore;

        SolrQuery solrQuery = new SolrQuery();
        solrQuery.setQuery(request.getQuery());
        solrQuery.setStart(request.getStart());
        solrQuery.setRows(request.getRows());

        if (request.getFields() != null && !request.getFields().isEmpty()) {
            solrQuery.setFields(request.getFields().toArray(new String[0]));
        }

        if (request.getFilters() != null) {
            request.getFilters().forEach((key, value) ->
                    solrQuery.addFilterQuery(key + ":" + value));
        }

        if (request.getSortField() != null) {
            SolrQuery.ORDER order = "asc".equalsIgnoreCase(request.getSortOrder())
                    ? SolrQuery.ORDER.asc : SolrQuery.ORDER.desc;
            solrQuery.addSort(request.getSortField(), order);
        }

        if (request.isHighlighting()) {
            solrQuery.setHighlight(true);
            solrQuery.setHighlightFragsize(200);
            solrQuery.addHighlightField("content");
            solrQuery.addHighlightField("title");
        }

        QueryResponse response = solrClient.query(core, solrQuery);
        return mapResponse(response, request);
    }

    public void rebuildIndex(String indexName) throws Exception {
        String core = indexName != null ? indexName : defaultCore;
        solrClient.deleteByQuery(core, "*:*");
        solrClient.commit(core);
    }

    public void updateIndex(String indexName, Map<String, Object> document) throws Exception {
        String core = indexName != null ? indexName : defaultCore;
        SolrInputDocument doc = new SolrInputDocument();
        document.forEach((key, value) -> doc.addField(key, value));
        solrClient.add(core, doc);
        solrClient.commit(core);
    }

    public IndexStatusResponse getIndexStatus(String indexName) throws Exception {
        String core = indexName != null ? indexName : defaultCore;
        SolrPingResponse pingResponse = solrClient.ping(core);

        IndexStatusResponse status = new IndexStatusResponse();
        status.setIndexName(core);
        status.setStatus(pingResponse.getStatus() == 0 ? "active" : "error");

        SolrQuery countQuery = new SolrQuery("*:*");
        countQuery.setRows(0);
        QueryResponse countResponse = solrClient.query(core, countQuery);
        status.setDocumentCount(countResponse.getResults().getNumFound());

        return status;
    }

    public void deleteIndex(String indexName) throws Exception {
        String core = indexName != null ? indexName : defaultCore;
        solrClient.deleteByQuery(core, "*:*");
        solrClient.commit(core);
    }

    private SearchResult mapResponse(QueryResponse response, SearchQueryRequest request) {
        SearchResult result = new SearchResult();
        SolrDocumentList docs = response.getResults();

        result.setTotalHits(docs.getNumFound());
        result.setStart(request.getStart());
        result.setRows(request.getRows());
        result.setQueryTimeMs(response.getQTime());

        List<SearchResult.SearchResultItem> items = new ArrayList<>();
        for (SolrDocument doc : docs) {
            SearchResult.SearchResultItem item = new SearchResult.SearchResultItem();
            item.setId(String.valueOf(doc.getFieldValue("id")));
            item.setPath(String.valueOf(doc.getFieldValue("path")));
            item.setTitle(String.valueOf(doc.getFieldValue("title")));
            item.setResourceType(String.valueOf(doc.getFieldValue("type")));

            Map<String, Object> fields = new HashMap<>();
            doc.getFieldNames().forEach(name -> fields.put(name, doc.getFieldValue(name)));
            item.setFields(fields);

            if (request.isHighlighting() && response.getHighlighting() != null) {
                String docId = item.getId();
                Map<String, List<String>> highlighting = response.getHighlighting().get(docId);
                if (highlighting != null) {
                    item.setHighlights(highlighting);
                }
            }

            items.add(item);
        }
        result.setItems(items);
        return result;
    }
}
