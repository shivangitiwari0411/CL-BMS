
package com.clbms.controller;

import com.clbms.service.DashboardAnalyticsService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;
import java.time.ZoneId;

@Controller
public class ReportsController {

    private final DashboardAnalyticsService analytics;

    public ReportsController(DashboardAnalyticsService analytics) {
        this.analytics = analytics;
    }

    @GetMapping("/reports")
    public String reports(
            @RequestParam(required = false, defaultValue = "year") String period,
            @RequestParam(required = false) LocalDate date,
            Model model) {

        LocalDate selectedDate = date != null
                ? date
                : LocalDate.now(ZoneId.of("Asia/Kolkata"));

        if (!period.equals("day")
                && !period.equals("week")
                && !period.equals("month")
                && !period.equals("year")
                && !period.equals("all")) {
            period = "year";
        }

        model.addAllAttributes(analytics.dashboardData());
        model.addAllAttributes(
                analytics.reportsData(period, selectedDate)
        );

        model.addAttribute("selectedPeriod", period);
        model.addAttribute("selectedDate", selectedDate);
        model.addAttribute("pageTitle", "Reports & Analytics");
        model.addAttribute("activePage", "reports");

        return "reports";
    }
}