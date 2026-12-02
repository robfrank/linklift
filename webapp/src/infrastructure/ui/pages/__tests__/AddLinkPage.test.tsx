import React from "react";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { createTheme, ThemeProvider } from "@mui/material/styles";
import { MemoryRouter } from "react-router-dom";
import { afterEach, describe, expect, it, jest } from "@jest/globals";
import "@testing-library/jest-dom";
import api from "../../../../infrastructure/api/axios-instance";
import { useAppStore } from "../../../../application/state/store";
import AddLinkPage from "../AddLinkPage";
import { SnackbarProvider } from "../../../../contexts/SnackbarContext";

// MSW 3 is ESM-only and cannot be required by this repo's CommonJS Jest setup, so the
// network boundary is observed by spying on the shared Axios instance (a collaborator,
// not the system under test). This still asserts the exact PUT body and error mapping.
const putSpy = jest.spyOn(api, "put");
const getSpy = jest.spyOn(api, "get");

const response = (data: unknown = {}) => ({ data, status: 201, statusText: "Created", headers: {}, config: {} as never });

const renderPage = () =>
  render(
    <MemoryRouter initialEntries={["/add"]}>
      <ThemeProvider theme={createTheme()}>
        <SnackbarProvider>
          <AddLinkPage />
        </SnackbarProvider>
      </ThemeProvider>
    </MemoryRouter>
  );

afterEach(() => {
  putSpy.mockReset();
  getSpy.mockReset();
  useAppStore.setState({ isAddingLink: false, addLinkError: null });
});

describe("AddLinkPage submission", () => {
  it("T-O1-3 sends exactly {url} and shows the success notification", async () => {
    putSpy.mockResolvedValue(response() as never);

    const user = userEvent.setup();
    renderPage();

    await user.type(screen.getByLabelText("URL"), "https://example.com");
    await user.click(screen.getByRole("button", { name: "Add Link" }));

    await waitFor(() => expect(putSpy).toHaveBeenCalledWith("/link", { url: "https://example.com" }));
    expect(await screen.findByText("Link added successfully!")).toBeInTheDocument();
  });

  it("T-O1-3 keeps the URL field and both buttons disabled while the request is pending", async () => {
    let release!: (value: unknown) => void;
    putSpy.mockImplementation(
      () =>
        new Promise((resolve) => {
          release = resolve;
        }) as never
    );

    const user = userEvent.setup();
    renderPage();

    await user.type(screen.getByLabelText("URL"), "https://example.com");
    await user.click(screen.getByRole("button", { name: "Add Link" }));

    await waitFor(() => expect(screen.getByLabelText("URL")).toBeDisabled());
    expect(screen.getByRole("button", { name: /cancel/i })).toBeDisabled();
    const submit = screen.getByRole("button", { name: /adding/i });
    expect(submit).toBeDisabled();
    expect(submit).toHaveTextContent("Adding...");

    release(response());
    expect(await screen.findByText("Link added successfully!")).toBeInTheDocument();
  });

  it("T-O1-4 sends nothing for an empty or non-absolute URL", async () => {
    const user = userEvent.setup();
    renderPage();
    const urlInput = screen.getByLabelText("URL");
    const submit = screen.getByRole("button", { name: "Add Link" });

    await user.click(submit);
    expect(await screen.findByText("URL is required")).toBeInTheDocument();
    expect(putSpy).not.toHaveBeenCalled();

    await user.type(urlInput, "not-a-url");
    await user.click(submit);
    expect(await screen.findByText("Please enter a valid URL")).toBeInTheDocument();
    expect(putSpy).not.toHaveBeenCalled();
  });

  it("T-O1-4 shows a duplicate-URL conflict message", async () => {
    putSpy.mockRejectedValue({ response: { status: 409, data: { message: "This URL already exists" } } } as never);

    const user = userEvent.setup();
    renderPage();

    await user.type(screen.getByLabelText("URL"), "https://example.com");
    await user.click(screen.getByRole("button", { name: "Add Link" }));

    expect(await screen.findByText("This URL already exists")).toBeInTheDocument();
  });

  it("T-O1-4 shows the success notification after a successful add", async () => {
    putSpy.mockResolvedValue(response() as never);

    const user = userEvent.setup();
    renderPage();

    await user.type(screen.getByLabelText("URL"), "https://example.com");
    await user.click(screen.getByRole("button", { name: "Add Link" }));

    expect(await screen.findByText("Link added successfully!")).toBeInTheDocument();
  });

  it("T-O3-3 does not re-fetch the list after adding", async () => {
    putSpy.mockResolvedValue(response() as never);

    const user = userEvent.setup();
    renderPage();

    await user.type(screen.getByLabelText("URL"), "https://example.com");
    await user.click(screen.getByRole("button", { name: "Add Link" }));

    expect(await screen.findByText("Link added successfully!")).toBeInTheDocument();
    expect(getSpy).not.toHaveBeenCalled();
  });
});
