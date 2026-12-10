# BarangayConnect User Manual

BarangayConnect has two kinds of users:

- **Admin**: barangay office staff who manage residents, complaints, service requests, appointments,
  emergency reports, community information and reports.
- **Resident**: community members who use the barangay's services and track their own records.

Every Resident page has a matching Admin page; both work on the same records, so a change made by the
Admin (for example a new status) is seen by the resident at once and produces a notification.

All screenshots use the synthetic sample data.

---

## 1. Getting started

### 1.1 Logging in
![Login](screenshots/01_login.png)

1. The Login Page shows **Welcome Back!**. Click **Admin** or **Resident**, depending on your account.
2. Enter your **username** and **password**. Tick **Show password** if you want to check what you typed.
3. Click **Log In** (or press Enter). Click **‹ Back** (or press Esc) to choose the other account type.

![Resident Login](screenshots/01b_login_form.png)

An Admin account can only log in through **Admin**, and a Resident account only through
**Resident**. If you choose the wrong one, the message tells you which one to use.

The line at the bottom shows whether the application can reach the database. If it is red,
see *Troubleshooting* in the README.

If the username or password is wrong, the message is always "Invalid username or password."
The app does not reveal whether the username exists. Deactivated accounts cannot log in.

### 1.2 Create Your Account (new residents)
![Create Your Account](screenshots/02_registration.png)

1. On the Login Page click **Create Your Account** (under the Admin and Resident buttons).
2. Choose a **username** (4–30 letters, numbers, `.` or `_`) and a **password** (at least
   8 characters with at least one letter and one number). Type the password again in
   **Confirm Password**. No personal information is needed at this step.
3. Click **Create Account**. Your new **Resident ID** (for example `RES-001`) is shown.
4. The Resident Login opens with your username filled in. Type your password and click **Log In**.
5. On your dashboard, complete your profile in **My Profile**. Until your profile is complete you
   cannot file complaints or request services.

Every account created this way is a **Resident** account. Admin accounts cannot be created
from the Login Page. When the barangay reaches 700 registered residents, registration is closed
and the screen tells you to contact the barangay office.

### 1.3 The main window
Both portals have the same layout and the official BarangayConnect colors: a **Navy Blue** sidebar,
**Royal Blue** for buttons and links, and **Teal Green** as the accent. The Admin portal highlights the
open page in blue, the Resident portal in teal. Every screen is available in **Light Mode** and
**Dark Mode** (see 1.4).

- **Sidebar** (left): logo, the Dashboard/Overview at the top, then the pages in **collapsible
  groups**, a red counter on **Notifications**, your name and photo, **Logout** and the version.
  - Click a group heading (for example *Service Management*) to open its pages; click it again to
    close it. The arrow on the right turns down when the group is open. The group of the page you are
    on opens by itself, and that page is highlighted.
  - **Admin portal:** groups open and close independently – several groups can stay open.
  - **Resident portal:** only one group is open at a time – opening a group closes the other one.
  - When a group with **Notifications** is closed, the unread counter is shown on the group heading.
  - Click the **menu button** (three lines, left of the page title) to collapse the sidebar to icons
    only and again to expand it. In icon-only mode, rest the mouse on an icon to see its name, and
    click a **group icon** to open a small menu with that group's pages. The group of the open page
    stays highlighted.

  ![Collapsed sidebar](screenshots/42_shell_collapsed_sidebar.png)
  ![Group menu in icon-only mode](screenshots/49_admin_collapsed_flyout.png)

- **Header** (top): where you are (for example *Admin Portal / Service Management*), the page title,
  today's date, the **theme button** (moon / sun, see 1.4), the **bell** and your **account chip**.
  Clicking the account chip opens the account
  menu: My Profile (residents), **Account Settings**, Notifications and **Log out**. Account Settings
  is opened **only from this menu**; it is not in the sidebar.

  ![Account menu](screenshots/44_shell_account_menu.png)

- **Tables** show 25–50 rows per page. *Showing 1-50 of 800* and **Previous / Next** are at the
  bottom. Move the mouse over a row to highlight it; double-click it to open its details. Text that
  does not fit ends with "..." and shows in full when you rest the mouse on it.
- **Buttons** that act on a record (View Details, Update Status ...) are under the table; select a row
  first. Buttons that create something (shown in this manual as **+ New ...**) have a **+** icon and
  sit at the top right.
- **Dates**: type them as YYYY-MM-DD or click the **calendar icon** in the field and pick a day
  (**Today** selects today's date).
- **Messages**: after a successful action a small message appears at the bottom right for a few
  seconds. Messages with a **reference number** open in a window so you can write the number down.
  Questions such as "Delete ...?" ask for confirmation; risky actions have a red button.

  ![Success message](screenshots/45_shell_toast.png)

- Empty lists show a picture and a message (for example "No announcements yet."), and counters show
  **0**: the system never shows invented records.
- Colored labels show the **status** (amber = Pending / Under Review, blue = New / Approved /
  Published, violet = In Progress / Processing / Responding, teal = Ready for Release, green =
  Resolved / Completed / Claimed, red = Rejected / No Show, grey = Closed / Cancelled / Draft) and the
  **priority** (red = Urgent, amber = High, blue = Normal, grey = Low).

### 1.4 Light Mode, Dark Mode and System default
Every account chooses its own **Appearance**. The choice is saved to your account (not to the
computer), so an Admin and a Resident who use the same computer each keep their own setting, and it
is still there after you log out, restart the application or log in on another computer.

- **Quick switch:** click the **moon** in the header to switch to Dark Mode, or the **sun** to switch
  back to Light Mode. The whole window changes at once; you do not need to log out or restart.
- **All options:** account menu > **Account Settings** > **Appearance**:
  - **System default** – follows your computer's light or dark setting (Windows: *Settings >
    Personalization > Colors > Choose your app mode*). If you change it there while BarangayConnect
    is open, the application follows within a few seconds. New accounts start here.
  - **Light** – bright surfaces for well-lit rooms.
  - **Dark** – dim surfaces that are easier on the eyes at night.
- The Login Page and *Create Your Account* follow the computer's setting, because nobody is logged in
  yet. Your own setting applies as soon as you log in.

  ![Appearance setting in Dark Mode](screenshots/64_dark_account_settings_appearance.png)
  ![Admin Overview in Dark Mode](screenshots/61_dark_admin_dashboard.png)
  ![Resident Dashboard in Dark Mode](screenshots/63_dark_resident_dashboard.png)

Status colors mean the same in both themes, and every status is also written as text.

### 1.5 Notifications
You get a notification when one of your records changes status, when your appointment is approved or
rescheduled, and when an announcement or event is published (you can switch the last one off in
**Account Settings**).

- Click the **bell** to see the latest notifications. Unread ones have a blue dot.
  **Mark all as read** clears the counter; **View all notifications** opens the Notifications page.

  ![Notification dropdown](screenshots/43_shell_notification_dropdown.png)

- The **Notifications** page lists every notification as a card. Unread cards are highlighted and
  marked **Unread**. **Click a card** to read it (it becomes read); when it is about a record, choose
  **Open ...** to see that record. **Unread only** and the search field filter the list.

---

## 2. Resident guide

The sidebar has **MAIN MENU** (Dashboard) and three groups, of which one is open at a time:

| Group | Pages |
|-------|-------|
| **Resident Services** | File a Complaint, Request Service, Appointments, Emergency Report |
| **Community** | Announcements, Events & Activities, Lost and Found, Feedback & Suggestions |
| **My Account** | My Activities, Notifications, My Profile |

**Account Settings** opens from the account menu (your name in the upper right).

![Resident sidebar](screenshots/50_resident_sidebar_single_expand.png)

### 2.1 Dashboard
![Resident dashboard](screenshots/19_resident_dashboard.png)

Shows your Resident ID, purok and contact details, whether your profile is complete, five counters
(pending complaints, active service requests, upcoming appointments, active emergency reports, unread
notifications), the latest announcements, upcoming events and your recent activities. The four buttons
start a complaint, a service request, an appointment or an emergency report.

The red **Emergency?** bar under the welcome banner is always on the Dashboard: its **Report an
Emergency** button opens the emergency report form directly.

### 2.2 My Profile (complete this first)
![My profile](screenshots/22_resident_profile.png)

The top of the page shows your photo, name, Resident ID, purok, whether your profile is complete and a
**profile completion** bar. Below are four tabs: **Personal Information**, **Account Information**,
**Security Settings**, **Profile Management**.
1. Click **Edit Profile**, fill in every field marked `*`: name, gender, date of birth (your age is
   calculated), contact number, nationality, civil status, complete address and **Purok** (1–7).
2. Click **Save Changes** (or **Cancel Changes**).
3. **Upload / Change Picture** (at the top right) adds a profile picture (JPG, PNG or GIF, up to 5 MB).
   It then also appears in the header and the sidebar.

Until the profile is complete, complaints, service requests and appointments ask you to complete it first.

### 2.3 File a Complaint
![File a complaint](screenshots/23_resident_file_complaint.png)

1. Open **File a Complaint** and click **+ File a Complaint**.
2. Choose one of the 15 **categories**. If you choose **Others**, type the category.
3. Enter the title, description, location and date of the incident.
4. Optionally **Add file** (evidence): JPG, PNG, GIF, PDF, DOC or DOCX, up to 5 MB each, at most 3.
   Images show a small preview. Files are checked by their content, not only by their name.
5. Tick **Request confidential handling** if the details should be seen only by authorized barangay staff.
6. Click **Submit Complaint** and confirm. A reference number such as `CMP-000801` is shown.

Status steps: **Pending → Under Review → In Progress → Resolved**, or **Rejected** (with remarks).
Your list (screenshot below) has search, status filter and sort; **View Details** shows the full
complaint, your evidence and every status change.

![My complaints](screenshots/20_resident_complaints.png)

### 2.4 Request Service
![Request service](screenshots/21_resident_requests.png)

Click **+ New Request**, choose a service from the barangay's list (the fee and requirements are shown
when the barangay has entered them), enter the purpose, attach supporting documents if needed, and submit.
Status steps: **Pending → Under Review → Approved → Processing → Ready for Release → Completed**,
or **Rejected** (with remarks). When it is *Ready for Release*, go to the barangay hall to claim it.

### 2.5 Appointments
![Appointments](screenshots/24_resident_appointments.png)

**+ Book an Appointment** lists the open schedules with free places. Choose one and a purpose, then
**Book Selected Schedule**. You cannot book the same schedule twice, and a full schedule cannot be booked.
**Cancel Appointment** works while it is Pending or Approved. The barangay may approve, reschedule,
reject, or mark it **Completed** or **No Show**.

### 2.6 Emergency Report
![Emergency report](screenshots/25_resident_emergency_report.png)

> This form does not replace emergency hotlines. If lives are in danger, call **911** or go to the
> nearest barangay tanod outpost first.

Click the large red **Report an Emergency** button at the top of the page (or the same button on the
Dashboard). Choose the type, describe it,
give the exact location and optionally add a photo, then confirm.
Every Admin is notified immediately. Status steps: **New → Acknowledged → Responding → Resolved → Closed**.

### 2.7 Announcements and Events & Activities
![Announcements](screenshots/26_resident_announcements.png)

Announcements are shown as cards with their category, date and first lines; important ones have a red
line and an **Important** label. **Click a card** to read the full announcement and its attachments.
Events are cards with a calendar date, time, place and a label (**Upcoming**, **Today**, **Past** or
**Cancelled**); choose *Upcoming events* or *Past events* and click a card to see the event.
Cancelled events stay visible with the reason.

![Events](screenshots/27_resident_events_activities.png)

### 2.8 Lost and Found
![Lost and found](screenshots/28_resident_lost_and_found.png)

**Report a Lost Item** or **Report a Found Item** with description, date, place, your contact details and
an optional photo. Your contact details are shown only to you and the barangay. The barangay marks the
item **Claimed** or **Returned**.

### 2.9 Feedback & Suggestions
![Feedback](screenshots/29_resident_feedback_suggestions.png)

**+ Submit Feedback**: feedback, a suggestion or a service rating (1–5). You are notified when the
barangay changes its handling status.

### 2.10 My Activities
![My activities](screenshots/30_resident_my_activities.png)

*(Called "My Transactions" in earlier versions.)* Your activity history: all your complaints, service requests, appointments, emergency reports, lost-and-found reports and
feedback in one list. Search by reference number or description, filter by type and status, choose the
sort order. **View Details** shows the record, its history and the related notifications.

### 2.11 Account Settings
![Account settings](screenshots/32_resident_account_settings.png)

Open it from the account menu: click your name in the upper right, then **Account Settings**.

Choose your **Appearance** (System default, Light or Dark – see 1.4), change your password, and choose
whether to be notified about new announcements and events.

---

## 3. Admin guide

The sidebar has **MAIN DASHBOARD** (Overview) and four groups that open and close independently
(several can be open at once; Service Management and Community Management are open when you log in):

| Group | Pages |
|-------|-------|
| **Resident Management** | Residents, Resident Accounts, Resident Profile Records |
| **Service Management** | Complaint Management, Service Request Management, Appointment Management, Emergency Reports |
| **Community Management** | Announcements, Events & Activities, Lost and Found, Feedback & Suggestions |
| **System Management** | Notifications, Reports and Analytics, Audit Trail |

**Account Settings** opens from the account menu (*Barangay Secretary* in the upper right). The former
*DSA Demonstration* screen has been removed from the application; the data structures and algorithms
themselves are still used by the modules (see `docs/dsa-analysis/DSA_ANALYSIS.md`).

![Admin sidebar](screenshots/48_admin_sidebar_groups.png)

### 3.1 Overview
![Admin dashboard](screenshots/03_admin_dashboard.png)

The Overview is arranged in sections:

- **Needs attention:** one chip per pending task – active emergency reports, urgent open complaints,
  complaints waiting for review, requests in the intake queue, appointments to approve, feedback to review
  and incomplete profiles. Click a chip to open its page with the matching filter applied; use
  **Clear dashboard filter** to remove that shortcut filter. Chips move to a new line on small windows.
- **Summary:** Residents, Complaints, Requests, Appointments and Emergencies, each with a short note.
  Appointment and emergency cards open the upcoming and active-record views respectively. The
  appointment approval count is independent of the five-row upcoming preview.
- **Performance Overview:** one-decimal resolution/completion rates, resolved/completed and total
  counts, plus open complaint/request counts for the selected period.
- **Analytics:** choose Today, This Week, This Month, This Year, All Time or a custom date range.
  Complaints by status (donut with percentages), service requests by status (bars), and the activity
  trend use submissions in that period; status charts show each record's current status. The Purok
  chart switches between complaint submissions, service-request submissions and current resident counts.
  **At a Glance** retains pending, under review and resolved complaints, pending requests, published
  announcements, upcoming events, feedback to review and unresolved lost and found.
- **Recent Records:** recent complaints, recent service requests, upcoming appointments and emergency
  reports. Click a row to open the record, or **View all** to open the module.
- **Activity and Actions:** the recent activity timeline from the audit trail (sign-ins, sign-outs,
  emergency reports, profile updates and other recorded actions) and six **Quick Actions**.

Cards keep a readable width: on a smaller window they move to the next row instead of being squeezed.

![Full Overview](screenshots/52_admin_overview_full.png)

The page refreshes when opened, on demand with **Refresh**, and every minute while Overview is visible.
Refresh requests are coalesced while a load is running. Initial loading and unavailable states are
shown explicitly; after a refresh failure, the last successfully loaded figures remain visible with
a **Retry** option.

### 3.2 Residents
![Residents](screenshots/04_admin_residents.png)

- **Search:** type an exact Resident ID (for example `RES-042`) for an instant lookup, or
  part of a name or address. Choose the **Sort by** order.
- **+ Add Resident:** enter the resident's details. Tick *Create a login account* to also give
  them a username and temporary password.

  ![Add resident](screenshots/16_dialog_add_resident.png)
- **View / Edit:** select a row (or double-click it) to correct any detail.
- **Activate / Deactivate:** a deactivated resident's account cannot log in, but all their
  records are kept.
- **Delete:** only for residents with **no** complaints or requests (for example a duplicate
  created by mistake). Otherwise, deactivate instead.

The system refuses to register the same person (same first name, last name and birth date) twice.

**Resident Accounts** lists every resident login with its Resident ID and profile state:
**Activate**, **Deactivate**, **Set New Password**.

![Resident accounts](screenshots/33_admin_resident_accounts.png)

**Resident Profile Records** shows complete and incomplete profiles (with purok and nationality);
**View Profile** opens the full record with the picture.

### 3.3 Complaints
**All Complaints tab**

![Complaints](screenshots/05_admin_complaints.png)

- Filter by text, status, priority and submission date range (`YYYY-MM-DD`), and choose a sort order.
- **View Details:** full complaint and history.
- **Set Priority:** Urgent, High, Normal or Low (open complaints only).
- **Assign Handler:** choose the Admin account responsible; shown in *Handled by*.
- **Update Status** opens this window (the new status, and remarks):

  ![Update status](screenshots/47_dialog_status_update.png)
- **Update Status:** Pending → Under Review → In Progress → Resolved, or Rejected. Remarks are
  **required** to reject. Resolved and Rejected complaints are closed and cannot change again.
  The resident is notified of every change.
- **Confidential complaints** show *Confidential* and hide the description, location and evidence.
  In **View Details**, **Open confidential details** reveals them; every opening is written to the audit trail.
- **+ Record Complaint:** for walk-in residents. Type their Resident ID and click **Find**,
  then fill in the form. You can set the priority immediately.

  ![Record complaint](screenshots/17_dialog_record_complaint.png)

**Priority Queue (Binary Heap) tab**

![Priority queue](screenshots/06_admin_priority_queue.png)

All open complaints in the order they should be handled: **Urgent → High → Normal → Low**,
and the oldest first within the same priority. **Handle Next (top of heap)** opens the status
update for the complaint at the top.

**Complaint details and history**

![Details](screenshots/18_dialog_complaint_details.png)

### 3.4 Service Requests
**All Requests tab**

![Service requests](screenshots/07_admin_requests.png)

- Filter by text, status and date range; sort by submission date, request number, type or status.
- **Find (Binary Search):** type an exact request number (for example `SR-000450`) to jump to it.
- **Update Status**, **View Details**, **+ Record Request** (walk-in) work like complaints.
  Statuses only move forward: Pending → Under Review → Approved → Processing → Ready for Release →
  Completed, or Rejected (with remarks). Invalid jumps are refused.

**Intake Queue (FIFO) tab**

![Intake queue](screenshots/08_admin_intake_queue.png)

New (Pending) requests in the order they arrived. Row #1 is the oldest. Click
**Accept Next Request (dequeue)** to accept it. It becomes **Under Review** and leaves the queue.

**Services tab:** the service catalogue residents choose from. **+ Add Service** / **Edit Service**:
name, description, fee, requirements, processing time, active or not. A service that is no longer
offered is deactivated, not deleted, so old requests keep their service name.

### 3.5 Appointment Management
![Appointments](screenshots/35_admin_appointment_management.png)

- **Schedules tab:** **+ Open Schedule** (date, start and end time, capacity); **Edit Schedule** changes
  capacity or closes it. Capacity can never be set below the number already booked.
- **Appointments tab:** filter (upcoming, past, all), **Update Status** (Approve, Reject, Cancel,
  Completed, No Show) and **Reschedule** to another schedule with free places. The resident is notified.

### 3.6 Emergency Reports
![Emergency reports](screenshots/36_admin_emergency_reports.png)

New, Acknowledged and Responding reports are listed first. **Update Status** (New → Acknowledged →
Responding → Resolved → Closed) with response notes; **View Details** shows photos and history.

### 3.7 Announcements and Events & Activities
![Announcements](screenshots/37_admin_announcements.png)

- **+ New Announcement**: title, category, text, "important" flag, optional publication date and time
  (scheduled announcements appear to residents only from that moment), attachments. It is saved as a
  **draft**. Then **Publish**, **Unpublish**, **Archive**, or **Delete Draft** (only drafts can be deleted;
  published ones are archived so the history is kept).
- **+ New Event**: saved as a draft, then **Publish** or **Cancel Event** (a reason is required).
  Residents are notified when an event is published, changed or cancelled.

### 3.8 Lost and Found, Feedback & Suggestions
- **Lost and Found:** **Update Status / Notes** to mark an item Claimed or Returned with notes
  (who claimed it, how it was verified).
- **Feedback:** **Review / Update** sets the category, handling status and **internal notes**. Internal
  notes are never shown to the resident.

### 3.9 Notifications
![Notifications](screenshots/41_admin_notifications.png)

**My Alerts**: your own notifications as cards (new emergency reports are red). **Sent to Residents**:
everything sent to residents (monitoring), and **Send Message to Residents** (everyone or one resident).

### 3.10 Reports
![Reports](screenshots/09_admin_reports.png)

1. Choose a report:
   - **Resident List**: all residents with status (date = registration date)
   - **Complaint Summary**: counts per category and status, totals by status and priority
   - **Service Request Summary**: counts per request type and status
   - **Pending Requests**: open requests, oldest first, with days waiting
   - **Resolved Complaints**: with days to resolve and the average
   - **Priority Complaint Summary**: open complaints in handling order
   - **Appointments**, **Emergency Reports**, **Events**, **Lost and Found**, **Feedback**
2. Optionally enter **From** / **To** dates (`YYYY-MM-DD`) and a **Status**. Leave them empty for all records.
3. Click **Generate**. Then use **Print** (system print dialog) or **Export CSV** (opens in Excel).

### 3.11 Audit Trail
![Audit trail](screenshots/10_admin_audit.png)

Every important action is recorded: logins and failed logins, logouts, registrations, resident
changes, every status, priority and assignment change in every module, opened confidential complaints,
publications, password changes and generated reports. The **Previous** and **New** columns show what
changed. Search by text and date range.

### 3.12 Account Settings
![Admin account settings](screenshots/53_admin_account_settings.png)

Open it from the account menu: click *Barangay Secretary* in the upper right, then **Account Settings**.
Choose your **Appearance** (System default, Light or Dark – see 1.4; it is saved for your Admin account
only), change your display name and password, and choose whether you are notified about announcements
and events. **Change the default `admin` password after the first login.**

Deleting a draft, rejecting or deactivating always asks first, with a red button:

![Confirmation](screenshots/46_dialog_confirm_danger.png)

---

## 4. Good practices for the barangay office
- Log out when leaving the computer.
- Back up the database regularly (see `database/README.md`).
- Deactivate residents who have moved away instead of deleting them.
- Always write clear remarks when rejecting a complaint or request; the resident will read them.
- Fill in the fee, requirements and processing time of each service (Service Request Management > Services).
- Open appointment schedules ahead of time so residents can book.
