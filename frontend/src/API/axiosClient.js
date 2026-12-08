import axios from "axios";


export const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL ||
  import.meta.env.VITE_API_URL ||
  "";

const axiosClient = axios.create({
  baseURL: API_BASE_URL,
  timeout: 30000,
  headers: {
    "Content-Type": "application/json",
  },
});

axiosClient.interceptors.request.use(
  (config) => {
    const token =
      sessionStorage.getItem("cityspaceAccessToken") ||
      localStorage.getItem("cityspaceAccessToken") ||
      sessionStorage.getItem("token") ||
      localStorage.getItem("token");

    if (token) {
      config.headers = config.headers || {};
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error) => Promise.reject(error),
);


axiosClient.interceptors.response.use(
  (response) => response,
  (error) => {
    if (import.meta.env.DEV) {
      console.warn(
        `[API Error] ${error.config?.method?.toUpperCase()} ${error.config?.url}:`,
        error.response?.data || error.message,
      );
    }
    return Promise.reject(error);
  },
);

export default axiosClient;
