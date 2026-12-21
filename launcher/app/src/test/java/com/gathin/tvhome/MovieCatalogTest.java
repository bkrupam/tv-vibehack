package com.gathin.tvhome;

import org.json.JSONObject;
import org.junit.Test;
import java.util.List;
import static org.junit.Assert.*;

public class MovieCatalogTest {
    @Test public void searchExcludesPeopleAdultAndMalformedTitles() throws Exception {
        JSONObject payload = new JSONObject("{\"results\":["
                + "{\"id\":1,\"media_type\":\"person\",\"name\":\"Actor\"},"
                + "{\"id\":2,\"media_type\":\"movie\",\"title\":\"Film\",\"release_date\":\"2024-02-01\"},"
                + "{\"id\":3,\"media_type\":\"tv\",\"name\":\"Series\"},"
                + "{\"id\":4,\"media_type\":\"movie\",\"title\":\"Adult film\",\"adult\":true},"
                + "{\"id\":0,\"media_type\":\"movie\",\"title\":\"Invalid\"},null]}");
        List<MovieCatalog.Title> result = MovieCatalog.parseTitles(payload);
        assertEquals(2, result.size());
        assertEquals("Film", result.get(0).name);
        assertEquals("2024", result.get(0).year);
        assertEquals("Series", result.get(1).name);
        assertEquals("", result.get(1).year);
    }

    @Test public void offersStayInIndiaAndPreferSubscriptionOverRental() throws Exception {
        JSONObject payload = new JSONObject("{\"results\":{"
                + "\"US\":{\"flatrate\":[{\"provider_name\":\"Netflix\"}]},"
                + "\"IN\":{\"flatrate\":[{\"provider_name\":\"Amazon Prime Video\"},"
                + "{\"provider_name\":\"JioCinema\"},{\"provider_name\":\"JioHotstar\"},"
                + "{\"provider_name\":\"JioHotstar Amazon Channel\"}],"
                + "\"rent\":[{\"provider_name\":\"Amazon Video\"}]}}}");
        List<MovieCatalog.Offer> offers = MovieCatalog.parseOffers(payload);
        assertEquals(2, offers.size());
        assertEquals(MovieCatalog.Service.PRIME, offers.get(0).service);
        assertEquals("flatrate", offers.get(0).kind);
        assertEquals(MovieCatalog.Service.HOTSTAR, offers.get(1).service);
    }

    @Test public void unknownAvailabilityIsNotInvented() throws Exception {
        assertTrue(MovieCatalog.parseOffers(new JSONObject("{\"results\":{\"US\":{}}}")).isEmpty());
        assertNull(MovieCatalog.Service.fromName("Sony Pictures Amazon Channel"));
        assertEquals(MovieCatalog.Service.MX, MovieCatalog.Service.fromName("Amazon MX Player"));
        assertEquals(MovieCatalog.Service.FANCODE, MovieCatalog.Service.fromName("FanCode"));
    }
}
