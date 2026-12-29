package com.sportstore.support;

import static com.sportstore.user.UserManagementService.EXPECTED_ACCOUNT_HEADER;
import static com.sportstore.user.UserManagementService.requireSessionAccount;

import java.security.Principal;
import java.util.List;

import com.sportstore.support.OrderSupportService.Conversation;
import com.sportstore.support.OrderSupportService.History;
import com.sportstore.support.OrderSupportService.Message;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class OrderSupportRestController {
    private final OrderSupportService support;

    public OrderSupportRestController(OrderSupportService support) {
        this.support = support;
    }

    @GetMapping("/orders/{id}/messages")
    public History buyerHistory(@PathVariable String id, Principal principal,
                                      @RequestHeader(name = EXPECTED_ACCOUNT_HEADER, required = false) String expected) {
        return support.history(requireSessionAccount(principal, expected), id, false);
    }

    @PostMapping("/orders/{id}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public Message buyerSend(@PathVariable String id, @RequestBody MessageRequest request, Principal principal,
                             @RequestHeader(name = EXPECTED_ACCOUNT_HEADER, required = false) String expected) {
        return support.send(requireSessionAccount(principal, expected), id, false, request.content());
    }

    @GetMapping("/seller/order-support")
    public List<Conversation> staffInbox(Principal principal,
                                         @RequestHeader(name = EXPECTED_ACCOUNT_HEADER, required = false) String expected) {
        return support.inbox(requireSessionAccount(principal, expected));
    }

    @GetMapping("/seller/order-support/{id}/messages")
    public History staffHistory(@PathVariable String id, Principal principal,
                                      @RequestHeader(name = EXPECTED_ACCOUNT_HEADER, required = false) String expected) {
        return support.history(requireSessionAccount(principal, expected), id, true);
    }

    @PostMapping("/seller/order-support/{id}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public Message staffSend(@PathVariable String id, @RequestBody MessageRequest request, Principal principal,
                             @RequestHeader(name = EXPECTED_ACCOUNT_HEADER, required = false) String expected) {
        return support.send(requireSessionAccount(principal, expected), id, true, request.content());
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> supportError(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode()).body(exception.getBody());
    }

    public record MessageRequest(String content) {}
}
