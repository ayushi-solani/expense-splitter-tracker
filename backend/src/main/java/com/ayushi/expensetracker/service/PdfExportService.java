package com.ayushi.expensetracker.service;

import com.ayushi.expensetracker.dto.BalanceResponse;
import com.ayushi.expensetracker.dto.ExpenseResponse;
import com.ayushi.expensetracker.dto.GroupResponse;
import com.ayushi.expensetracker.dto.SettlementResponse;
import com.ayushi.expensetracker.dto.SettlementSuggestion;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.properties.UnitValue;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class PdfExportService {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");

    private final GroupService groupService;
    private final ExpenseService expenseService;
    private final BalanceService balanceService;
    private final SettlementService settlementService;

    public PdfExportService(GroupService groupService, ExpenseService expenseService,
                            BalanceService balanceService, SettlementService settlementService) {
        this.groupService = groupService;
        this.expenseService = expenseService;
        this.balanceService = balanceService;
        this.settlementService = settlementService;
    }

    public byte[] buildGroupSummary(Long groupId, String email) {
        // The first call below checks that the caller is a member of the group
        List<BalanceResponse> balances = balanceService.getBalances(groupId, email);
        List<SettlementSuggestion> suggestions = balanceService.suggestSettlements(groupId, email);
        List<ExpenseResponse> expenses = expenseService.getGroupExpenses(groupId, email);
        List<SettlementResponse> settlements = settlementService.getSettlements(groupId, email);
        GroupResponse group = groupService.getGroup(groupId);
        String currency = group.getDefaultCurrency();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (Document doc = new Document(new PdfDocument(new PdfWriter(out)))) {

            doc.add(new Paragraph("Group summary: " + group.getName()).setBold().setFontSize(18));
            doc.add(new Paragraph("Generated " + LocalDateTime.now().format(STAMP)
                    + "   |   Currency: " + currency).setFontSize(9));

            // Balances
            doc.add(heading("Balances"));
            Table balanceTable = table(3, 3f, 2f, 2f);
            header(balanceTable, "Member", "Net balance", "Status");
            for (BalanceResponse b : balances) {
                int sign = b.netBalance().signum();
                String status = sign > 0 ? "is owed" : sign < 0 ? "owes" : "settled";
                row(balanceTable, b.email(), money(currency, b.netBalance()), status);
            }
            doc.add(balanceTable);

            // Suggested payments
            doc.add(heading("Suggested payments to settle up"));
            if (suggestions.isEmpty()) {
                doc.add(new Paragraph("Everyone is settled up."));
            } else {
                Table suggestionTable = table(3, 3f, 3f, 2f);
                header(suggestionTable, "From", "To", "Amount");
                for (SettlementSuggestion s : suggestions) {
                    row(suggestionTable, s.fromEmail(), s.toEmail(), money(currency, s.amount()));
                }
                doc.add(suggestionTable);
            }

            // Expenses
            doc.add(heading("Expenses"));
            if (expenses.isEmpty()) {
                doc.add(new Paragraph("No expenses yet."));
            } else {
                Table expenseTable = table(5, 2f, 3f, 3f, 2f, 2f);
                header(expenseTable, "Date", "Description", "Paid by", "Category", "Amount");
                for (ExpenseResponse e : expenses) {
                    row(expenseTable, e.getExpenseDate().toString(), e.getDescription(),
                            e.getPaidByEmail(), e.getCategory(), money(e.getCurrency(), e.getAmount()));
                }
                doc.add(expenseTable);
            }

            // Payments already recorded
            doc.add(heading("Settlements recorded"));
            if (settlements.isEmpty()) {
                doc.add(new Paragraph("No settlements recorded yet."));
            } else {
                Table settlementTable = table(4, 3f, 3f, 3f, 2f);
                header(settlementTable, "Date", "From", "To", "Amount");
                for (SettlementResponse s : settlements) {
                    row(settlementTable, s.settledAt().format(STAMP), s.fromEmail(), s.toEmail(),
                            money(currency, s.amount()));
                }
                doc.add(settlementTable);
            }
        }
        return out.toByteArray();
    }

    private Paragraph heading(String text) {
        return new Paragraph(text).setBold().setFontSize(13).setMarginTop(16);
    }

    private Table table(int columns, float... widths) {
        return new Table(UnitValue.createPercentArray(widths)).useAllAvailableWidth();
    }

    private void header(Table table, String... labels) {
        for (String label : labels) {
            table.addHeaderCell(new Cell().add(new Paragraph(label).setBold().setFontSize(10)));
        }
    }

    private void row(Table table, String... values) {
        for (String value : values) {
            table.addCell(new Cell().add(new Paragraph(value).setFontSize(10)));
        }
    }

    private String money(String currency, BigDecimal amount) {
        return currency + " " + amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}