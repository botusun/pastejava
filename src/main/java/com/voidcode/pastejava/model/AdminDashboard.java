package com.voidcode.pastejava.model;

import java.util.ArrayList;
import java.util.List;

public class AdminDashboard {

	private final List<AdminPaste> pastes = new ArrayList<>();

	private final AdminStats stats = new AdminStats();

	public List<AdminPaste> getPastes() {
		return pastes;
	}

	public AdminStats getStats() {
		return stats;
	}

}
