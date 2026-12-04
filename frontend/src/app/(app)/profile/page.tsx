"use client";

import { useState } from "react";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Badge } from "@/components/ui/badge";
import { useAuth } from "@/lib/auth";
import { api } from "@/lib/api";
import { KeyRound, UserRound } from "lucide-react";
import type { UserDto } from "@/lib/types";

export default function ProfilePage() {
  const { user, updateUser } = useAuth();
  const [fullName, setFullName] = useState(user?.fullName ?? "");
  const [githubLogin, setGithubLogin] = useState(user?.githubLogin ?? "");
  const [profileMessage, setProfileMessage] = useState<string | null>(null);
  const [profileError, setProfileError] = useState<string | null>(null);
  const [savingProfile, setSavingProfile] = useState(false);

  const [currentPassword, setCurrentPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [passwordMessage, setPasswordMessage] = useState<string | null>(null);
  const [passwordError, setPasswordError] = useState<string | null>(null);
  const [savingPassword, setSavingPassword] = useState(false);

  const saveProfile = async () => {
    setProfileError(null);
    setProfileMessage(null);
    if (!fullName.trim()) {
      setProfileError("A name is required.");
      return;
    }
    setSavingProfile(true);
    try {
      const updated = await api.patch<UserDto>("/api/profile", {
        fullName: fullName.trim(),
        githubLogin: githubLogin.trim() || null,
      });
      updateUser(updated);
      setProfileMessage("Profile updated.");
    } catch (exception) {
      setProfileError(exception instanceof Error ? exception.message : "Profile update failed");
    } finally {
      setSavingProfile(false);
    }
  };

  const changePassword = async () => {
    setPasswordError(null);
    setPasswordMessage(null);
    if (newPassword.length < 8) {
      setPasswordError("The new password must be at least 8 characters long.");
      return;
    }
    if (newPassword !== confirmPassword) {
      setPasswordError("The passwords do not match.");
      return;
    }
    setSavingPassword(true);
    try {
      await api.post("/api/auth/change-password", { currentPassword, newPassword });
      setPasswordMessage("Password updated.");
      setCurrentPassword("");
      setNewPassword("");
      setConfirmPassword("");
    } catch (exception) {
      setPasswordError(exception instanceof Error ? exception.message : "Password change failed");
    } finally {
      setSavingPassword(false);
    }
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold tracking-tight">Profile Settings</h1>
        <p className="text-sm text-muted-foreground">
          Your account details and GitHub identity used for commit attribution.
        </p>
      </div>

      <div className="grid gap-4 lg:grid-cols-2">
        <Card>
          <CardHeader>
            <CardTitle className="flex items-center gap-2 text-base">
              <UserRound className="h-4 w-4" />
              Profile
            </CardTitle>
            <CardDescription>
              Your GitHub login links your commits to your account.
            </CardDescription>
          </CardHeader>
          <CardContent className="space-y-4">
            <div className="flex justify-between gap-2 text-sm">
              <span className="text-muted-foreground">Email</span>
              <span>{user?.email ?? "—"}</span>
            </div>
            <div className="flex justify-between gap-2 text-sm">
              <span className="text-muted-foreground">Role</span>
              <Badge variant="outline">{user?.role}</Badge>
            </div>
            <div className="space-y-2">
              <Label htmlFor="full-name">Full name</Label>
              <Input
                id="full-name"
                value={fullName}
                onChange={(e) => setFullName(e.target.value)}
              />
            </div>
            <div className="space-y-2">
              <Label htmlFor="github-login">GitHub login</Label>
              <Input
                id="github-login"
                value={githubLogin}
                onChange={(e) => setGithubLogin(e.target.value)}
                placeholder="your-github-username"
              />
            </div>
            {profileError ? <p className="text-sm text-red-400">{profileError}</p> : null}
            {profileMessage ? <p className="text-sm text-emerald-400">{profileMessage}</p> : null}
            <Button onClick={saveProfile} disabled={savingProfile}>
              {savingProfile ? "Saving…" : "Save profile"}
            </Button>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle className="flex items-center gap-2 text-base">
              <KeyRound className="h-4 w-4" />
              Change password
            </CardTitle>
            <CardDescription>Choose a new password for your account.</CardDescription>
          </CardHeader>
          <CardContent className="space-y-4">
            <div className="space-y-2">
              <Label htmlFor="current">Current password</Label>
              <Input
                id="current"
                type="password"
                value={currentPassword}
                onChange={(e) => setCurrentPassword(e.target.value)}
              />
            </div>
            <div className="space-y-2">
              <Label htmlFor="new">New password</Label>
              <Input
                id="new"
                type="password"
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
              />
            </div>
            <div className="space-y-2">
              <Label htmlFor="confirm">Confirm new password</Label>
              <Input
                id="confirm"
                type="password"
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
              />
            </div>
            {passwordError ? <p className="text-sm text-red-400">{passwordError}</p> : null}
            {passwordMessage ? (
              <p className="text-sm text-emerald-400">{passwordMessage}</p>
            ) : null}
            <Button
              onClick={changePassword}
              disabled={savingPassword || !currentPassword || !newPassword}
            >
              {savingPassword ? "Saving…" : "Update password"}
            </Button>
          </CardContent>
        </Card>
      </div>
    </div>
  );
}
