package com.ticketbooking.controller;

import com.ticketbooking.service.EventService;
import com.ticketbooking.service.ShowService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/events")
public class EventController {

    private final EventService eventService;
    private final ShowService showService;

    public EventController(EventService eventService, ShowService showService) {
        this.eventService = eventService;
        this.showService = showService;
    }

    @GetMapping
    public String listEvents(Model model) {
        model.addAttribute("events", eventService.getAllActiveEvents());
        return "events";
    }

    @GetMapping("/{id}/shows")
    public String showsForEvent(@PathVariable("id") Long id, Model model) {
        model.addAttribute("event", eventService.getById(id));
        model.addAttribute("shows", showService.getShowsForEvent(id));
        return "shows";
    }
}
