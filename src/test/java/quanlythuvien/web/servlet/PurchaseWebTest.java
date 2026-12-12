package quanlythuvien.web.servlet;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.dao.PurchaseOrderDao;
import quanlythuvien.service.LibraryException;

import javax.servlet.http.HttpServletRequest;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Form parsing limits for the purchase order screen.
 */
@DisplayName("PurchaseWeb - gioi han dong hang cua form")
class PurchaseWebTest {

    private static final int MAX_LINES = 50;
    private static final String DOCUMENT_ID = "DOC1";

    @Test
    @DisplayName("readItems chap nhan dung 50 dong")
    void readItems_AtCap_IsAccepted() {
        HttpServletRequest request = requestWithLines(MAX_LINES);

        List<PurchaseOrderDao.Item> items = PurchaseWeb.readItems(request);

        assertThat(items).hasSize(MAX_LINES);
    }

    @Test
    @DisplayName("readItems tu choi dong thu 51")
    void readItems_OverCap_IsRejected() {
        HttpServletRequest request = requestWithLines(MAX_LINES + 1);

        assertThatThrownBy(() -> PurchaseWeb.readItems(request))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining(String.valueOf(MAX_LINES));
    }

    private static HttpServletRequest requestWithLines(int lines) {
        String[] documents = new String[lines];
        String[] quantities = new String[lines];
        String[] prices = new String[lines];
        Arrays.fill(documents, DOCUMENT_ID);
        Arrays.fill(quantities, "1");
        Arrays.fill(prices, "1000");
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getParameterValues("documentId")).thenReturn(documents);
        when(request.getParameterValues("quantity")).thenReturn(quantities);
        when(request.getParameterValues("unitPrice")).thenReturn(prices);
        return request;
    }
}
