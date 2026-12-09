package app.filestash.platform.support;

import app.filestash.platform.payment.PaymentServiceImpl;
import app.filestash.platform.support.domain.Booking;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;

@Controller
@RequestMapping("/support/")
public class SupportController {
	
	private static final Logger logger = LoggerFactory.getLogger(SupportController.class);

	@Value("${filestash.form}")
	private String formTarget;

	@Autowired
	MeetingService meetingService;

	@GetMapping("/ticket/new")
	public String createTicketPage(Model model, HttpServletRequest request) {
		if (request.getParameter("ok") != null) {
			model.addAttribute("message", "DONE");
			return "message";
		}
		model.addAttribute("target", formTarget);
		model.addAttribute("redirect", request.getRequestURL() + "?ok");
		return "support_ticket_creation";
	}
	
	@GetMapping("/book")
	public String createMeeting(Model model, HttpServletResponse response) {
		try {
			model.addAttribute("availability", meetingService.getAvailability());
			return "support_meeting";
		} catch (Exception e) {
			logger.warn("booking::availability msg={}", String.valueOf(e.getMessage()).replaceAll("\\s+", " "));
			response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
			model.addAttribute("status", HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
			model.addAttribute("message", "Booking is unavailable at the moment, please try again later");
			return "error";
		}
	}

	@PostMapping("/book")
	@ResponseBody
	public ResponseEntity<String> book(@RequestBody Booking booking) {
		try {
			meetingService.book(booking);
			return ResponseEntity.ok("ok");
		} catch (Exception e) {
			return ResponseEntity.badRequest().body(e.getMessage());
		}
	}
}
