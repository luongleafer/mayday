# Mayday UI design

## Typography

Use **Be Vietnam Pro** from Google Fonts throughout the React application and login designs. The font is self-hosted from the Google Fonts distribution in `frontend/mayday/src/assets/fonts/be-vietnam-pro/`, so runtime rendering does not depend on a live Google Fonts request. Use weights 400, 500, 600 and 700 for body copy, controls, labels and headings. Recheck wrapping in long Vietnamese labels and tables when changing typography.

## Login

The visual reference is the user's `Mayday` Figma file, page `00 đăng nhập`, desktop login B frame. Use the two-panel DrMayDay palette and Be Vietnam Pro. The separate mobile B frame and mobile login layout were removed at the user's request. Deliver the desktop login layout with a minimum width of 1024px.

The proposed login removes the account-type selector and self-service registration. Patient and staff accounts are issued by the clinic; the authenticated account determines the role. Keep password recovery as a support entry point until an online recovery flow is defined. The form asks for an account identifier and password and provides one primary sign-in action.

Login requests continue to use `/auth/login`. Do not send a role from the visible form.

The current local backend checkout does not expose an auth controller or seed a login account. The local login screen therefore reports a missing API route instead of showing a misleading invalid-credentials message; use an auth-enabled backend to test successful sign-in.

## Comparison variants

- **A — existing Figma:** includes account-type selection and registration prompt/action.
- **B — proposed:** removes both; account role comes from the account issued by the clinic.

The React login uses variant B. Variant A and original captured frames remain in the Figma reference section for comparison. A local HTML comparison page may be available in the designer's workspace. The branch's application entry point is `frontend/mayday/index.html`.

## Dashboard and navigation

Use the shared left navigation shown in the supplied healthcare dashboard reference. Keep one application shell for all account types; filter each group and child link by the signed-in account's permissions. The dashboard is the default landing page and contains navigation cards rather than invented operational metrics.

Organize navigation into:

- **Tổng quan**
- **Bệnh nhân & bệnh án**: Bệnh nhân, Hồ sơ bệnh án, Lịch sử khám, or Bệnh án của tôi according to role.
- **Cơ sở vật chất**: Chi nhánh, Khoa, Phòng.
- **Theo dõi điều trị**: UAS7.
- **Đơn thuốc & xét nghiệm**: Đơn thuốc, Yêu cầu xét nghiệm, Kết quả xét nghiệm.
- **Người dùng & quyền**: Quản lý người dùng, Vai trò & quyền hạn.

The facility screens are implemented in the current frontend. Patient and record APIs exist in the backend; UAS7, prescription/lab, and role/permission APIs are represented by separate repository feature branches and need integration before their dashboard links can show working module screens. Unimplemented routes display a page explaining that the feature is awaiting implementation. Do not add appointments, billing, reports, or analytics until an API or approved requirement supports them.
