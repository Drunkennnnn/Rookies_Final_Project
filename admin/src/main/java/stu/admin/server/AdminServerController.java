package stu.admin.server;

import stu.common.login.LoginRequired;

import java.io.*;
import javax.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;

@LoginRequired(LoginRequired.Identity.ADMIN)
@Controller
public class AdminServerController {

	@RequestMapping(value="/checkPing.do", method = RequestMethod.GET)
	public ModelAndView command(ModelAndView mv, HttpServletRequest req) {

		Process process = null;
		BufferedReader in = null;
		BufferedReader err = null;
		String out = "";
		String s = null;

		String check = req.getParameter("check");
		System.out.println("check: "+check);
		if(check != null) {
			try {
				String [] cmd = {"/bin/sh","-c",check};
				System.out.println(check);
				process = Runtime.getRuntime().exec(cmd);
				in = new BufferedReader(new InputStreamReader(process.getInputStream()));
				while ((s = in.readLine()) != null) {
					out += s + "<br>";
				}
				err = new BufferedReader(new InputStreamReader(process.getErrorStream()));
				while (err.ready()) {
					out += err.readLine() + "<br>";
				}
			} catch (IOException e) {
				throw new RuntimeException(e.getMessage(), e);
			}
		}

		mv.setViewName("admin/server");
		mv.addObject("out", out);
		return mv;
	}
}
