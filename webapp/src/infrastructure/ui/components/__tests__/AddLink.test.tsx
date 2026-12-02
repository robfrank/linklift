import React from "react";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { createTheme, ThemeProvider } from "@mui/material/styles";
import { describe, expect, it, jest } from "@jest/globals";
import "@testing-library/jest-dom";
import { AddLink } from "../AddLink";

const theme = createTheme();

const renderForm = (overrides: { loading?: boolean } = {}) => {
  const onSubmit = jest.fn();
  const onCancel = jest.fn();
  render(
    <ThemeProvider theme={theme}>
      <AddLink onSubmit={onSubmit} onCancel={onCancel} loading={overrides.loading ?? false} />
    </ThemeProvider>
  );
  return { onSubmit, onCancel };
};

describe("AddLink form", () => {
  it("T-O1-2 renders only a URL field", async () => {
    renderForm();

    expect(screen.getByText("Add New Link")).toBeInTheDocument();
    expect(screen.getByLabelText("URL")).toBeInTheDocument();
    expect(screen.getAllByRole("textbox")).toHaveLength(1);
    expect(screen.queryByLabelText(/title/i)).not.toBeInTheDocument();
    expect(screen.queryByLabelText(/description/i)).not.toBeInTheDocument();
    expect(screen.queryByText(/descriptive title/i)).not.toBeInTheDocument();
  });

  it("T-O1-2 requires a URL", async () => {
    const { onSubmit } = renderForm();
    const user = userEvent.setup();

    await user.click(screen.getByRole("button", { name: "Add Link" }));

    expect(await screen.findByText("URL is required")).toBeInTheDocument();
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it("T-O1-2 requires an absolute URL", async () => {
    const { onSubmit } = renderForm();
    const user = userEvent.setup();

    await user.type(screen.getByLabelText("URL"), "not-a-url");
    await user.click(screen.getByRole("button", { name: "Add Link" }));

    expect(await screen.findByText("Please enter a valid URL")).toBeInTheDocument();
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it("T-O1-3 disables the URL field and both buttons while adding", async () => {
    renderForm({ loading: true });

    expect(screen.getByLabelText("URL")).toBeDisabled();
    expect(screen.getByRole("button", { name: /cancel/i })).toBeDisabled();
    const submit = screen.getByRole("button", { name: /adding/i });
    expect(submit).toBeDisabled();
    expect(submit).toHaveTextContent("Adding...");
  });
});
