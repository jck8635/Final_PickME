// 진입점 — 프로젝트 구성 또는 공통 기능을 담당하는 파일이다.
import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { BrowserRouter } from "react-router";
import App from "./App";
import { AuthProvider, FlashProvider } from "./lib/app-context";
import "./styles/index.css";
import "./styles/community-dialog.css";

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <BrowserRouter>
      <FlashProvider>
        <AuthProvider>
          <App />
        </AuthProvider>
      </FlashProvider>
    </BrowserRouter>
  </StrictMode>,
);
