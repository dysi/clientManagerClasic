import { mount, flushPromises } from "@vue/test-utils";
import { beforeEach, describe, expect, it, vi } from "vitest";
import PrimeVue from "primevue/config";
import ToastService from "primevue/toastservice";
const mocks = vi.hoisted(() => ({ request: vi.fn(), confirm: vi.fn() }));
vi.mock("../../services/http", () => ({ request: mocks.request, ApiError: class extends Error {} }));
vi.mock("vue-router", () => ({ onBeforeRouteLeave: () => undefined }));
vi.mock("../../composables/useConfirmAction", () => ({ useConfirmAction: () => mocks.confirm }));
import AlertConfigurationPage from "./AlertConfigurationPage.vue";
function mountForm() {
  return mount(AlertConfigurationPage, {
    global: { plugins: [[PrimeVue, { unstyled: true }], ToastService], stubs: { RouterLink: true } },
  });
}
beforeEach(() => {
  vi.resetAllMocks();
  mocks.request.mockResolvedValue({ licenciaAvisoVencimientoDias: 10 });
});
describe("configuracion de alertas", () => {
  it("carga y guarda el plazo elegido", async () => {
    const wrapper = mountForm();
    try {
      await flushPromises();
      expect(wrapper.get<HTMLInputElement>("#license-notice-days").element.value).toBe("10");
      await wrapper.get("#license-notice-days").setValue("7");
      await wrapper.get("#license-notice-days").trigger("blur");
      mocks.request.mockResolvedValue({ licenciaAvisoVencimientoDias: 7 });
      await wrapper.get("form").trigger("submit");
      await flushPromises();
      expect(mocks.request).toHaveBeenLastCalledWith("/web/api/parameters/alerts", {
        method: "PUT", body: JSON.stringify({ licenciaAvisoVencimientoDias: 7 }),
      });
    } finally { wrapper.unmount(); }
  });
  it("permite reintentar una carga fallida", async () => {
    mocks.request.mockRejectedValueOnce(new Error("Error de carga"));
    const wrapper = mountForm();
    try {
      await flushPromises();
      expect(wrapper.text()).toContain("Error de carga");
      expect(wrapper.find("form").exists()).toBe(false);
      await wrapper.findAll("button").find(button => button.text().includes("Reintentar"))?.trigger("click");
      await flushPromises();
      expect(wrapper.find("form").exists()).toBe(true);
    } finally { wrapper.unmount(); }
  });
});
