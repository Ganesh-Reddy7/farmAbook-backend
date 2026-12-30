package com.farmabook.farmAbook.catalog.location.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PincodeApiClientTest {

    private final ObjectMapper json = new ObjectMapper();

    @Test
    void readsThePlaceOfAnAnswer() throws Exception {
        assertThat(PincodeApiClient.parse(json.readTree("""
                [{"Message":"Number of pincode(s) found:2","Status":"Success","PostOffice":[
                  {"Name":"Karakamukkala","Block":"Vidapanakal","District":"Ananthapur","State":"Andhra Pradesh"},
                  {"Name":"Other","Block":"Vidapanakal","District":"Ananthapur","State":"Andhra Pradesh"}]}]""")))
                .contains(new PincodeApiClient.Place("Vidapanakal", "Ananthapur", "Andhra Pradesh"));
        assertThat(PincodeApiClient.parse(json.readTree("""
                [{"PostOffice":[{"Name":"Ongole","Block":"NA","District":"Prakasam","State":"Andhra Pradesh"}]}]""")))
                .get().extracting(PincodeApiClient.Place::place).isEqualTo("Ongole");
    }

    @Test
    void findsNothingInAnswersWithoutPlace() throws Exception {
        assertThat(PincodeApiClient.parse(json.readTree("""
                [{"Message":"No records found","Status":"Error","PostOffice":null}]"""))).isEmpty();
        assertThat(PincodeApiClient.parse(null)).isEmpty();
    }
}
