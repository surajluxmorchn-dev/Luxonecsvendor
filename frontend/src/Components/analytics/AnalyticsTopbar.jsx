import { NavLink } from "react-router-dom";
import "./AnalyticsTopbar.css";

export default function AnalyticsTopbar() {
  return (
    <header className="analytics-topbar">
      <nav className="analytics-topbar-tabs" aria-label="Analytics pages">
        <NavLink
          className={({ isActive }) =>
            `analytics-topbar-tab${isActive ? " is-active" : ""}`
          }
          to="/analytics/revenue"
          end
        >
          Revenue
        </NavLink>
        <NavLink
          className={({ isActive }) =>
            `analytics-topbar-tab${isActive ? " is-active" : ""}`
          }
          to="/analytics/booking-overview"
          end
        >
          Bookings
        </NavLink>
        <NavLink
          className={({ isActive }) =>
            `analytics-topbar-tab${isActive ? " is-active" : ""}`
          }
          to="/analytics/customer-growth"
          end
        >
          Customers
        </NavLink>
      </nav>
    </header>
  );
}
