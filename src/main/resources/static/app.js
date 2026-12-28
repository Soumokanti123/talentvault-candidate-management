(() => {
    "use strict";

    const API_BASE = "/api/v1/candidates";

    const state = {
        page: 0,
        size: 20,
        totalPages: 1,
        editingId: null,
        editingVersion: null,
        deletingCandidate: null,
        activeCandidateId: null,
        searchTimer: null
    };

    const $ = (id) => document.getElementById(id);

    // Safe DOM creation helper: never interpolates user input into innerHTML.
    function el(tag, attrs = {}, ...children) {
        const node = document.createElement(tag);
        for (const [k, v] of Object.entries(attrs)) {
            if (v === null || v === undefined || v === false) continue;
            if (k === "className") {
                node.className = v;
            } else if (k.startsWith("on") && typeof v === "function") {
                node.addEventListener(k.slice(2).toLowerCase(), v);
            } else {
                node.setAttribute(k, String(v));
            }
        }
        for (const child of children.flat()) {
            if (child === null || child === undefined || child === false) continue;
            node.appendChild(child instanceof Node ? child : document.createTextNode(String(child)));
        }
        return node;
    }

    function showToast(message, isError = false) {
        const toast = el("div", { className: `toast${isError ? " error" : ""}` }, message);
        $("toastContainer").appendChild(toast);
        setTimeout(() => toast.remove(), 3500);
    }

    async function apiFetch(url, options = {}) {
        const response = await fetch(url, {
            headers: {
                "Content-Type": "application/json",
                ...(options.headers || {})
            },
            ...options
        });

        if (response.status === 204) {
            return null;
        }

        const contentType = response.headers.get("content-type") || "";
        const payload = contentType.includes("json") ? await response.json() : await response.text();

        if (!response.ok) {
            const err = new Error(payload?.detail || payload?.title || `Request failed (${response.status})`);
            err.status = response.status;
            err.problem = payload;
            throw err;
        }
        return payload;
    }

    function buildQueryParams({ includePaging = true } = {}) {
        const params = new URLSearchParams();
        const q = $("searchInput").value.trim();
        const status = $("statusFilter").value;
        const source = $("sourceFilter").value;
        const location = $("locationFilter").value.trim();
        const skillsRaw = $("skillsFilter").value.trim();
        const skillMatch = $("skillMatchSelect").value;
        const minExp = $("minExpFilter").value;
        const maxExp = $("maxExpFilter").value;
        const minSalary = $("minSalaryFilter").value;
        const maxSalary = $("maxSalaryFilter").value;

        if (q) params.set("q", q);
        if (status) params.set("status", status);
        if (source) params.set("source", source);
        if (location) params.set("location", location);
        if (skillsRaw) {
            skillsRaw.split(",").map((s) => s.trim()).filter(Boolean).forEach((s) => params.append("skills", s));
            params.set("skillMatch", skillMatch);
        }
        if (minExp !== "") params.set("minExperience", minExp);
        if (maxExp !== "") params.set("maxExperience", maxExp);
        if (minSalary !== "") params.set("minExpectedSalary", minSalary);
        if (maxSalary !== "") params.set("maxExpectedSalary", maxSalary);

        params.set("sortBy", $("sortBySelect").value);
        params.set("sortDir", $("sortDirSelect").value);

        if (includePaging) {
            params.set("page", String(state.page));
            params.set("size", String(state.size));
        }
        return params;
    }

    function formatCurrency(value, currency = "USD") {
        if (value === null || value === undefined) return "—";
        try {
            return new Intl.NumberFormat("en-US", {
                style: "currency",
                currency: currency || "USD",
                maximumFractionDigits: 0
            }).format(value);
        } catch {
            return `${currency || "USD"} ${Number(value).toLocaleString()}`;
        }
    }

    function formatDate(iso) {
        if (!iso) return "—";
        return new Date(iso).toLocaleDateString("en-US", {
            year: "numeric", month: "short", day: "numeric"
        });
    }

    function initials(first, last) {
        return `${(first || "")[0] || ""}${(last || "")[0] || ""}`.toUpperCase() || "?";
    }

    async function loadStats() {
        try {
            const stats = await apiFetch(`${API_BASE}/stats`);
            const activeStatus = $("statusFilter").value;
            const strip = $("statsStrip");
            strip.replaceChildren();

            const addCard = (label, value, statusFilter = null, isStatic = false) => {
                const isActive = !isStatic && ((statusFilter === "" && activeStatus === "") || (statusFilter && statusFilter === activeStatus));
                const card = el(
                    isStatic ? "div" : "button",
                    {
                        type: isStatic ? null : "button",
                        className: `stat-card${isActive ? " active" : ""}${isStatic ? " static" : ""}`,
                        onClick: isStatic ? null : () => {
                            $("statusFilter").value = statusFilter;
                            state.page = 0;
                            refreshAll();
                        }
                    },
                    el("div", { className: "stat-label" }, label),
                    el("div", { className: "stat-value" }, value)
                );
                strip.appendChild(card);
            };

            addCard("Total", stats.totalCandidates, "");
            ["NEW", "SCREENING", "INTERVIEW", "OFFER", "HIRED", "REJECTED"].forEach((s) => {
                addCard(s.charAt(0) + s.slice(1).toLowerCase(), stats.countByStatus?.[s] ?? 0, s);
            });
            addCard("Avg Exp", `${stats.averageYearsOfExperience ?? 0}y`, null, true);
        } catch (err) {
            showToast(`Could not load stats: ${err.message}`, true);
        }
    }

    async function loadKnownSkills() {
        try {
            const skills = await apiFetch(`${API_BASE}/skills`);
            const datalist = $("knownSkillsList");
            datalist.replaceChildren(...skills.map((s) => el("option", { value: s })));
        } catch {
            // Non-critical autocomplete hint
        }
    }

    async function loadCandidates() {
        const errorBanner = $("errorBanner");
        errorBanner.classList.add("hidden");

        try {
            const params = buildQueryParams({ includePaging: true });
            const data = await apiFetch(`${API_BASE}?${params.toString()}`);

            state.totalPages = Math.max(1, data.totalPages || 1);
            $("resultsCount").textContent = data.totalElements === 1
                ? "1 candidate found"
                : `${data.totalElements} candidates found`;
            $("pageIndicator").textContent = `Page ${data.page + 1} of ${state.totalPages}`;
            $("prevPageBtn").disabled = !data.hasPrevious;
            $("nextPageBtn").disabled = !data.hasNext;

            const body = $("candidatesBody");
            body.replaceChildren();

            if (!data.items || data.items.length === 0) {
                $("emptyState").classList.remove("hidden");
                return;
            }
            $("emptyState").classList.add("hidden");

            for (const c of data.items) {
                const skillChips = (c.skills || []).slice(0, 4).map((s) => el("span", { className: "skill-chip" }, s));
                if ((c.skills || []).length > 4) {
                    skillChips.push(el("span", { className: "skill-chip" }, `+${c.skills.length - 4}`));
                }

                const row = el(
                    "tr",
                    {},
                    el("td", {},
                        el("div", { className: "candidate-cell" },
                            el("div", { className: "avatar", "aria-hidden": "true" }, initials(c.firstName, c.lastName)),
                            el("div", {},
                                el("button", { className: "candidate-name", type: "button", onClick: () => openDetail(c.id) }, c.fullName),
                                el("div", { className: "cell-sub" }, c.email)
                            )
                        )
                    ),
                    el("td", {},
                        el("div", {}, c.currentTitle || "—"),
                        el("div", { className: "cell-sub" }, c.currentCompany || "")
                    ),
                    el("td", {}, c.location || "—"),
                    el("td", {}, el("div", { className: "skill-list" }, skillChips)),
                    el("td", {}, `${c.yearsOfExperience ?? 0} yrs`),
                    el("td", {}, formatCurrency(c.expectedSalary, c.currency)),
                    el("td", {}, el("span", { className: `badge badge-${c.status}` }, c.status)),
                    el("td", { className: "actions-col" },
                        el("div", { className: "row-actions" },
                            el("button", { className: "btn btn-ghost btn-sm", type: "button", onClick: () => openDetail(c.id) }, "View"),
                            el("button", { className: "btn btn-secondary btn-sm", type: "button", onClick: () => openEditModal(c) }, "Edit"),
                            el("button", { className: "btn btn-ghost btn-sm", type: "button", onClick: () => openDeleteModal(c) }, "Delete")
                        )
                    )
                );
                body.appendChild(row);
            }
        } catch (err) {
            errorBanner.textContent = err.message;
            errorBanner.classList.remove("hidden");
            $("candidatesBody").replaceChildren();
            $("resultsCount").textContent = "Unable to load candidates";
        }
    }

    function refreshAll() {
        loadCandidates();
        loadStats();
    }

    function clearFormErrors() {
        $("formGlobalError").classList.add("hidden");
        $("formGlobalError").textContent = "";
        document.querySelectorAll(".field-error").forEach((span) => { span.textContent = ""; });
    }

    function openCreateModal() {
        state.editingId = null;
        state.editingVersion = null;
        clearFormErrors();
        $("candidateForm").reset();
        $("fCurrency").value = "USD";
        $("fExperience").value = "0";
        $("fStatus").value = "NEW";
        $("fSource").value = "OTHER";
        $("modalTitle").textContent = "New Candidate";
        $("candidateModal").classList.remove("hidden");
        $("fFirstName").focus();
    }

    function openEditModal(c) {
        state.editingId = c.id;
        state.editingVersion = c.version;
        clearFormErrors();
        $("modalTitle").textContent = `Edit ${c.fullName}`;
        $("fFirstName").value = c.firstName || "";
        $("fLastName").value = c.lastName || "";
        $("fEmail").value = c.email || "";
        $("fPhone").value = c.phone || "";
        $("fTitle").value = c.currentTitle || "";
        $("fCompany").value = c.currentCompany || "";
        $("fLocation").value = c.location || "";
        $("fExperience").value = c.yearsOfExperience ?? 0;
        $("fSalary").value = c.expectedSalary ?? "";
        $("fCurrency").value = c.currency || "USD";
        $("fStatus").value = c.status || "NEW";
        $("fSource").value = c.source || "OTHER";
        $("fLinkedin").value = c.linkedinUrl || "";
        $("fResume").value = c.resumeUrl || "";
        $("fSkills").value = (c.skills || []).join(", ");
        $("fSummary").value = c.summary || "";
        $("candidateModal").classList.remove("hidden");
        $("fFirstName").focus();
    }

    function closeModal() {
        $("candidateModal").classList.add("hidden");
    }

    async function handleSaveCandidate(event) {
        event.preventDefault();
        clearFormErrors();

        const skillsList = $("fSkills").value
            .split(",")
            .map((s) => s.trim())
            .filter(Boolean);

        const payload = {
            firstName: $("fFirstName").value.trim(),
            lastName: $("fLastName").value.trim(),
            email: $("fEmail").value.trim(),
            phone: $("fPhone").value.trim() || null,
            currentTitle: $("fTitle").value.trim() || null,
            currentCompany: $("fCompany").value.trim() || null,
            location: $("fLocation").value.trim() || null,
            yearsOfExperience: $("fExperience").value === "" ? 0 : Number($("fExperience").value),
            expectedSalary: $("fSalary").value === "" ? null : Number($("fSalary").value),
            currency: $("fCurrency").value.trim() || "USD",
            status: $("fStatus").value,
            source: $("fSource").value,
            linkedinUrl: $("fLinkedin").value.trim() || null,
            resumeUrl: $("fResume").value.trim() || null,
            summary: $("fSummary").value.trim() || null,
            skills: skillsList
        };

        if (state.editingId) {
            payload.version = state.editingVersion;
        }

        const btn = $("saveCandidateBtn");
        btn.disabled = true;
        try {
            if (state.editingId) {
                await apiFetch(`${API_BASE}/${state.editingId}`, {
                    method: "PUT",
                    body: JSON.stringify(payload)
                });
                showToast("Candidate updated.");
            } else {
                await apiFetch(API_BASE, {
                    method: "POST",
                    body: JSON.stringify(payload)
                });
                showToast("Candidate created.");
            }
            closeModal();
            await loadKnownSkills();
            refreshAll();
            if (state.activeCandidateId && state.activeCandidateId === state.editingId) {
                openDetail(state.activeCandidateId);
            }
        } catch (err) {
            const fieldErrors = err.problem?.errors;
            if (fieldErrors && typeof fieldErrors === "object") {
                for (const [field, msg] of Object.entries(fieldErrors)) {
                    const span = document.querySelector(`[data-error-for="${field}"]`);
                    if (span) span.textContent = msg;
                }
            }
            $("formGlobalError").textContent = err.message;
            $("formGlobalError").classList.remove("hidden");
        } finally {
            btn.disabled = false;
        }
    }

    function openDeleteModal(c) {
        state.deletingCandidate = c;
        $("deleteMessage").textContent = `Are you sure you want to remove ${c.fullName} (${c.email}) from the active pipeline?`;
        $("deleteModal").classList.remove("hidden");
    }

    function closeDeleteModal() {
        state.deletingCandidate = null;
        $("deleteModal").classList.add("hidden");
    }

    async function confirmDelete() {
        if (!state.deletingCandidate) return;
        const target = state.deletingCandidate;
        $("confirmDeleteBtn").disabled = true;
        try {
            await apiFetch(`${API_BASE}/${target.id}`, { method: "DELETE" });
            showToast(`Removed ${target.fullName}.`);
            if (state.activeCandidateId === target.id) {
                closeDrawer();
            }
            closeDeleteModal();
            refreshAll();
        } catch (err) {
            showToast(err.message, true);
        } finally {
            $("confirmDeleteBtn").disabled = false;
        }
    }

    async function openDetail(id) {
        state.activeCandidateId = id;
        $("detailDrawer").classList.remove("hidden");
        const body = $("drawerBody");
        body.replaceChildren(el("p", { className: "subtitle" }, "Loading candidate profile..."));

        try {
            const [c, notes] = await Promise.all([
                apiFetch(`${API_BASE}/${id}`),
                apiFetch(`${API_BASE}/${id}/notes`)
            ]);

            $("drawerName").textContent = c.fullName;
            $("drawerSubtitle").textContent = [c.currentTitle, c.currentCompany].filter(Boolean).join(" at ") || c.email;

            const statusActions = (c.allowedNextStatuses || []).length === 0
                ? el("p", { className: "cell-sub" }, "Terminal status — no further transitions.")
                : el("div", { className: "status-buttons" },
                    c.allowedNextStatuses.map((nextStatus) =>
                        el("button", {
                            type: "button",
                            className: "btn btn-secondary btn-sm",
                            onClick: () => transitionStatus(c.id, nextStatus, c.version)
                        }, `Move to ${nextStatus}`)
                    )
                );

            const links = [];
            if (c.linkedinUrl) {
                links.push(el("a", { href: c.linkedinUrl, target: "_blank", rel: "noopener noreferrer" }, "LinkedIn Profile ↗"));
            }
            if (c.resumeUrl) {
                links.push(el("a", { href: c.resumeUrl, target: "_blank", rel: "noopener noreferrer" }, "Resume / CV ↗"));
            }

            const notesList = el("div", {},
                notes.length === 0
                    ? el("p", { className: "cell-sub" }, "No recruiter notes yet.")
                    : notes.map((n) =>
                        el("div", { className: "note-card" },
                            el("div", { className: "note-meta" },
                                el("strong", {}, n.author),
                                el("span", {}, formatDate(n.createdAt))
                            ),
                            el("p", { className: "note-content" }, n.content)
                        )
                    )
            );

            const noteAuthorInput = el("input", { type: "text", placeholder: "Your name (e.g. Recruiter)", required: true, maxlength: "120" });
            const noteContentInput = el("textarea", { rows: "2", placeholder: "Add interview feedback or follow-up note...", required: true, maxlength: "2000" });
            const noteForm = el("form", {
                className: "note-form",
                onSubmit: async (e) => {
                    e.preventDefault();
                    const author = noteAuthorInput.value.trim();
                    const content = noteContentInput.value.trim();
                    if (!author || !content) return;
                    try {
                        await apiFetch(`${API_BASE}/${c.id}/notes`, {
                            method: "POST",
                            body: JSON.stringify({ author, content })
                        });
                        showToast("Note added.");
                        openDetail(c.id);
                    } catch (err) {
                        showToast(err.message, true);
                    }
                }
            },
                noteAuthorInput,
                noteContentInput,
                el("button", { type: "submit", className: "btn btn-primary btn-sm" }, "Add Note")
            );

            body.replaceChildren(
                el("div", { className: "detail-section" },
                    el("div", { style: "display:flex; justify-content:space-between; align-items:center; gap:8px;" },
                        el("span", { className: `badge badge-${c.status}` }, c.status),
                        el("button", {
                            type: "button",
                            className: "btn btn-secondary btn-sm",
                            onClick: () => openEditModal(c)
                        }, "Edit Profile")
                    )
                ),
                el("div", { className: "detail-section" },
                    el("h3", {}, "Transition Status"),
                    statusActions
                ),
                el("div", { className: "detail-section" },
                    el("h3", {}, "Profile Details"),
                    el("div", { className: "detail-grid" },
                        detailItem("Email", c.email),
                        detailItem("Phone", c.phone || "—"),
                        detailItem("Location", c.location || "—"),
                        detailItem("Experience", `${c.yearsOfExperience ?? 0} years`),
                        detailItem("Expected Salary", formatCurrency(c.expectedSalary, c.currency)),
                        detailItem("Source", c.source),
                        detailItem("Created", formatDate(c.createdAt)),
                        detailItem("Last Updated", formatDate(c.updatedAt))
                    )
                ),
                links.length > 0 ? el("div", { className: "detail-section" }, el("h3", {}, "Links"), el("div", { className: "detail-links" }, links)) : null,
                el("div", { className: "detail-section" },
                    el("h3", {}, "Skills"),
                    (c.skills || []).length > 0
                        ? el("div", { className: "skill-list" }, c.skills.map((s) => el("span", { className: "skill-chip" }, s)))
                        : el("p", { className: "cell-sub" }, "No skills listed.")
                ),
                c.summary ? el("div", { className: "detail-section" }, el("h3", {}, "Summary"), el("p", { className: "note-content" }, c.summary)) : null,
                el("div", { className: "detail-section" },
                    el("h3", {}, `Recruiter Notes (${notes.length})`),
                    notesList,
                    noteForm
                )
            );
        } catch (err) {
            body.replaceChildren(el("div", { className: "error-banner" }, err.message));
        }
    }

    function detailItem(label, value) {
        return el("div", {},
            el("div", { className: "detail-item-label" }, label),
            el("div", {}, value)
        );
    }

    async function transitionStatus(id, targetStatus, version) {
        try {
            await apiFetch(`${API_BASE}/${id}/status`, {
                method: "PATCH",
                body: JSON.stringify({ status: targetStatus, version })
            });
            showToast(`Status updated to ${targetStatus}.`);
            refreshAll();
            openDetail(id);
        } catch (err) {
            showToast(err.message, true);
        }
    }

    function closeDrawer() {
        state.activeCandidateId = null;
        $("detailDrawer").classList.add("hidden");
    }

    function resetFilters() {
        $("searchInput").value = "";
        $("statusFilter").value = "";
        $("sourceFilter").value = "";
        $("locationFilter").value = "";
        $("skillsFilter").value = "";
        $("skillMatchSelect").value = "ALL";
        $("minExpFilter").value = "";
        $("maxExpFilter").value = "";
        $("minSalaryFilter").value = "";
        $("maxSalaryFilter").value = "";
        $("sortBySelect").value = "createdAt";
        $("sortDirSelect").value = "desc";
        state.page = 0;
        refreshAll();
    }

    function scheduleFilterReload() {
        clearTimeout(state.searchTimer);
        state.searchTimer = setTimeout(() => {
            state.page = 0;
            refreshAll();
        }, 250);
    }

    function bindEvents() {
        $("newCandidateBtn").addEventListener("click", openCreateModal);
        $("closeModalBtn").addEventListener("click", closeModal);
        $("cancelModalBtn").addEventListener("click", closeModal);
        $("candidateForm").addEventListener("submit", handleSaveCandidate);
        $("closeDrawerBtn").addEventListener("click", closeDrawer);
        $("cancelDeleteBtn").addEventListener("click", closeDeleteModal);
        $("confirmDeleteBtn").addEventListener("click", confirmDelete);
        $("clearFiltersBtn").addEventListener("click", resetFilters);

        $("toggleFiltersBtn").addEventListener("click", () => {
            $("advancedFilters").classList.toggle("collapsed");
        });

        $("exportCsvBtn").addEventListener("click", () => {
            const params = buildQueryParams({ includePaging: false });
            window.location.href = `${API_BASE}/export?${params.toString()}`;
        });

        $("prevPageBtn").addEventListener("click", () => {
            if (state.page > 0) {
                state.page -= 1;
                loadCandidates();
            }
        });

        $("nextPageBtn").addEventListener("click", () => {
            if (state.page + 1 < state.totalPages) {
                state.page += 1;
                loadCandidates();
            }
        });

        $("pageSizeSelect").addEventListener("change", (e) => {
            state.size = Number(e.target.value);
            state.page = 0;
            loadCandidates();
        });

        ["searchInput", "locationFilter", "skillsFilter", "minExpFilter", "maxExpFilter", "minSalaryFilter", "maxSalaryFilter"].forEach((id) => {
            $(id).addEventListener("input", scheduleFilterReload);
        });

        ["statusFilter", "sourceFilter", "skillMatchSelect", "sortBySelect", "sortDirSelect"].forEach((id) => {
            $(id).addEventListener("change", () => {
                state.page = 0;
                refreshAll();
            });
        });

        // Close overlays on backdrop click or Escape
        $("candidateModal").addEventListener("click", (e) => { if (e.target === $("candidateModal")) closeModal(); });
        $("detailDrawer").addEventListener("click", (e) => { if (e.target === $("detailDrawer")) closeDrawer(); });
        $("deleteModal").addEventListener("click", (e) => { if (e.target === $("deleteModal")) closeDeleteModal(); });
        document.addEventListener("keydown", (e) => {
            if (e.key === "Escape") {
                closeModal();
                closeDrawer();
                closeDeleteModal();
            }
        });
    }

    bindEvents();
    loadKnownSkills();
    refreshAll();
})();
